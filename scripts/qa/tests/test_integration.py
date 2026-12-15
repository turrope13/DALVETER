import hashlib
import shutil
import tempfile
import unittest
import zipfile
from pathlib import Path
from integration import rehearse, portable, changes

@unittest.skipUnless(shutil.which('git'),'Git required')
class Integration(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.root=Path(self.tmp.name)
    def tearDown(self): self.tmp.cleanup()
    def base(self,entries=None):
        p=self.root/'base.zip'
        with zipfile.ZipFile(p,'w') as z:
            for k,v in (entries if entries is not None else [('app/Main.kt','one\n')]): z.writestr(k,v)
        return p
    def patch(self,name='a.patch',old='one',new='two',target='app/Main.kt'):
        return self.raw(name,f'diff --git a/{target} b/{target}\n--- a/{target}\n+++ b/{target}\n@@ -1 +1 @@\n-{old}\n+{new}\n')
    def raw(self,name,body):
        p=self.root/name; p.write_text(body,encoding='utf-8'); return p
    def hash(self,p):
        Path(str(p)+'.sha256').write_text(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n')
    def ok(self,r): self.assertEqual(r['result'],'REHEARSAL_PASS',r)
    def blocked(self,r): self.assertEqual(r['result'],'BLOCKED',r)
    def test_ordered(self):
        r=rehearse(self.base(),[self.patch(),self.patch('b.patch','two','three')]); self.ok(r)
        self.assertEqual(r['net_changes']['modified'],['app/Main.kt']); self.assertEqual(len(r['overlaps']),1)
    def test_reversed(self): self.blocked(rehearse(self.base(),[self.patch('b.patch','two','three'),self.patch()]))
    def test_conflict_stops(self):
        r=rehearse(self.base(),[self.patch(),self.patch('b.patch','one','three'),self.patch('c.patch','two','four')]); self.blocked(r)
        self.assertEqual([x['status'] for x in r['steps']],['APPLIED_IN_TEMP','BLOCKED']); self.assertNotIn('net_changes',r)
    def test_wrong_base_hash(self): self.blocked(rehearse(self.base(),[self.patch()],expected_base='0'*64))
    def test_right_base_hash(self):
        b=self.base(); self.ok(rehearse(b,[self.patch()],expected_base=hashlib.sha256(b.read_bytes()).hexdigest()))
    def test_required_hash_missing(self): self.blocked(rehearse(self.base(),[self.patch()],require_hash=True))
    def test_required_hash_valid(self):
        b,p=self.base(),self.patch(); self.hash(b); self.hash(p); self.ok(rehearse(b,[p],require_hash=True))
    def test_tampered_patch(self):
        b,p=self.base(),self.patch(); self.hash(p); p.write_text(p.read_text()+'\n'); self.blocked(rehearse(b,[p]))
    def test_strip_root(self): self.ok(rehearse(self.base([('repo/app/Main.kt','one\n')]),[self.patch()],strip_root=True))
    def test_no_implicit_strip(self): self.blocked(rehearse(self.base([('repo/app/Main.kt','one\n')]),[self.patch()]))
    def test_multiple_roots(self): self.blocked(rehearse(self.base([('a/app/Main.kt','one\n'),('b/file','x')]),[self.patch()],strip_root=True))
    def test_git_metadata_base(self): self.blocked(rehearse(self.base([('app/Main.kt','one\n'),('.git/config','bad')]),[self.patch()]))
    def test_git_metadata_patch(self): self.blocked(rehearse(self.base(),[self.patch(target='.git/config')]))
    def test_unsafe_base(self): self.blocked(rehearse(self.base([('../escape','x')]),[self.patch()]))
    def test_symlink_patch(self):
        p=self.raw('link.patch','diff --git a/link b/link\nnew file mode 120000\n--- /dev/null\n+++ b/link\n@@ -0,0 +1 @@\n+../x\n'); self.blocked(rehearse(self.base(),[p]))
    def test_add_and_delete(self):
        p=self.raw('add.patch','diff --git a/new b/new\nnew file mode 100644\n--- /dev/null\n+++ b/new\n@@ -0,0 +1 @@\n+new\n'); q=self.raw('delete.patch','diff --git a/app/Main.kt b/app/Main.kt\ndeleted file mode 100644\n--- a/app/Main.kt\n+++ /dev/null\n@@ -1 +0,0 @@\n-one\n'); r=rehearse(self.base(),[p,q]); self.ok(r); self.assertEqual(r['net_changes'],{'added':['new'],'deleted':['app/Main.kt'],'modified':[]})
    def test_duplicate_patch(self):
        p=self.patch(); self.blocked(rehearse(self.base(),[p,p]))
    def test_input_unchanged(self):
        b,p=self.base(),self.patch(); old=[x.read_bytes() for x in (b,p)]; self.ok(rehearse(b,[p])); self.assertEqual(old,[x.read_bytes() for x in (b,p)])
    def test_reproducibility(self):
        b,p=self.base(),self.patch(); a=rehearse(b,[p]); c=rehearse(b,[p]); self.ok(a); self.ok(c); self.assertEqual(a['final_inventory_sha256'],c['final_inventory_sha256'])
    def test_ignored_file(self): self.ok(rehearse(self.base([('.gitignore','app/\n'),('app/Main.kt','one\n')]),[self.patch()]))
    def test_portable(self):
        for p in ('CON.txt','a/.GIT/config','a/b.','a/b ','a/b:c','a/../b','a/.gitmodules'):
            with self.subTest(p=p): self.assertFalse(portable(p))
    def test_empty_base(self): self.blocked(rehearse(self.base([]),[self.patch()]))
    def test_missing_input(self): self.blocked(rehearse(self.root/'missing.zip',[self.patch()]))
    def test_executable_change(self):
        p=self.raw('mode.patch','diff --git a/app/Main.kt b/app/Main.kt\nold mode 100644\nnew mode 100755\n'); r=rehearse(self.base(),[p]); self.ok(r); self.assertEqual(r['net_changes']['modified'],['app/Main.kt'])
    def test_changes(self): self.assertEqual(changes({'a':1,'b':2},{'b':3,'c':4}),{'added':['c'],'deleted':['a'],'modified':['b']})
    def test_rename(self):
        p=self.raw('rename.patch','diff --git a/app/Main.kt b/app/Other.kt\nsimilarity index 100%\nrename from app/Main.kt\nrename to app/Other.kt\n'); r=rehearse(self.base(),[p]); self.ok(r); self.assertEqual(r['net_changes']['added'],['app/Other.kt']); self.assertEqual(r['net_changes']['deleted'],['app/Main.kt'])
    def test_case_collision(self):
        p=self.raw('add.patch','diff --git a/app/main.kt b/app/main.kt\nnew file mode 100644\n--- /dev/null\n+++ b/app/main.kt\n@@ -0,0 +1 @@\n+x\n'); self.blocked(rehearse(self.base(),[p]))
    def test_no_patches(self): self.blocked(rehearse(self.base(),[]))
    def test_undeclared_target(self):
        p=self.raw('wrong.patch','diff --git a/decoy b/decoy\n--- a/app/Main.kt\n+++ b/app/Main.kt\n@@ -1 +1 @@\n-one\n+two\n'); self.blocked(rehearse(self.base(),[p]))
