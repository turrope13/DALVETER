import hashlib
import io
import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from restore_checkpoint import restore, digest_file

sha = lambda b: hashlib.sha256(b).hexdigest()

class RestoreTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.base = self.root/'base.zip'
        self.bundle = self.root/'bundle.zip'
        self.output = self.root/'output.zip'
        self.before = {'DALVETER_UNIFIED/a': b'old', 'DALVETER_UNIFIED/b': b'unchanged'}
        self.delta = {'DALVETER_UNIFIED/a': b'new', 'DALVETER_UNIFIED/c': b'added'}
        self.expected = self.before | self.delta
        self.zip(self.base, self.before)
    def tearDown(self): self.tmp.cleanup()
    def zip(self, dest, files):
        with zipfile.ZipFile(dest, 'w') as z:
            for k,v in files.items(): z.writestr(k,v)
    def pack(self, mutate=lambda m:None):
        buf=io.BytesIO(); self.zip(buf,self.delta); data=buf.getvalue()
        m=dict(format='dalveter-cumulative-v1',base_sha256=digest_file(self.base),delta_sha256=sha(data),target_sha256='0'*64,removed=[],files={k:sha(v) for k,v in self.expected.items()})
        mutate(m)
        self.zip(self.bundle, {'RESTORE_MANIFEST.json':json.dumps(m), 'CUMULATIVE_DELTA.zip':data})
    def reject(self):
        with self.assertRaises((ValueError, KeyError, zipfile.BadZipFile)): restore(self.base,self.bundle,self.output)
        self.assertFalse(self.output.exists())
    def test_roundtrip(self):
        self.pack(); self.assertTrue(restore(self.base,self.bundle,self.output)['content_verified'])
        with zipfile.ZipFile(self.output) as z: self.assertEqual({n:z.read(n) for n in z.namelist()},self.expected)
    def test_wrong_base(self): self.pack(lambda m:m.update(base_sha256='bad')); self.reject()
    def test_wrong_delta(self): self.pack(lambda m:m.update(delta_sha256='bad')); self.reject()
    def test_wrong_entry(self): self.pack(lambda m:m['files'].update({'DALVETER_UNIFIED/a':'bad'})); self.reject()
    def test_wrong_manifest_names(self): self.pack(lambda m:m['files'].pop('DALVETER_UNIFIED/c')); self.reject()
    def test_unsafe_path(self):
        self.delta['DALVETER_UNIFIED/../escape']=b'x'; self.expected.update(self.delta); self.pack(); self.reject()
    def test_remove_explicit(self):
        self.expected.pop('DALVETER_UNIFIED/b');self.pack(lambda m:m.update(removed=['DALVETER_UNIFIED/b']));restore(self.base,self.bundle,self.output)
        with zipfile.ZipFile(self.output) as z:self.assertNotIn('DALVETER_UNIFIED/b',z.namelist())
    def test_remove_modified_rejected(self): self.pack(lambda m:m.update(removed=['DALVETER_UNIFIED/a']));self.reject()
    def test_no_overwrite(self):
        self.output.write_bytes(b'keep');self.pack()
        with self.assertRaises(FileExistsError):restore(self.base,self.bundle,self.output)
        self.assertEqual(self.output.read_bytes(),b'keep')
    def test_duplicate_source(self):
        import warnings
        with warnings.catch_warnings():
            warnings.simplefilter('ignore');
            with zipfile.ZipFile(self.base,'a') as z:z.writestr('DALVETER_UNIFIED/a',b'x')
        self.pack(); self.reject()

    def test_symlink_entry(self):
        import stat
        with zipfile.ZipFile(self.base,'a') as z:
            info=zipfile.ZipInfo('DALVETER_UNIFIED/link'); info.create_system=3
            info.external_attr=(stat.S_IFLNK|0o777)<<16
            z.writestr(info,b'a')
        self.expected['DALVETER_UNIFIED/link']=b'a'; self.pack(); self.reject()
    def test_invalid_target_digest(self):
        self.pack(lambda m:m.update(target_sha256='bad')); self.reject()
    def test_nonstring_removal(self):
        self.pack(lambda m:m.update(removed=[{}])); self.reject()
    def test_duplicate_manifest_key(self):
        self.pack()
        with zipfile.ZipFile(self.bundle) as z:
            m=z.read('RESTORE_MANIFEST.json'); d=z.read('CUMULATIVE_DELTA.zip')
        self.zip(self.bundle, {'RESTORE_MANIFEST.json':b'{"format":"shadow",'+m[1:], 'CUMULATIVE_DELTA.zip':d})
        self.reject()

    def test_file_directory_conflict(self):
        self.delta['DALVETER_UNIFIED/b/child']=b'x'; self.expected.update(self.delta); self.pack(); self.reject()
    def test_case_alias_across_archives(self):
        self.delta['DALVETER_UNIFIED/B']=b'x'; self.expected.update(self.delta); self.pack(); self.reject()
    def test_case_alias_in_directory(self):
        self.delta['DALVETER_UNIFIED/Folder/a']=b'x'; self.delta['DALVETER_UNIFIED/folder/b']=b'y'; self.expected.update(self.delta); self.pack(); self.reject()
    def test_control_character_name(self):
        self.delta['DALVETER_UNIFIED/b\nname']=b'x'; self.expected.update(self.delta); self.pack(); self.reject()
    def test_base_changes_during_restore_not_published(self):
        from unittest.mock import patch
        import restore_checkpoint as module
        self.pack(); original=module.digest_file
        def mutate_after_output_hash(path):
            result=original(path)
            with open(self.base,'ab') as stream: stream.write(b'changed')
            return result
        with patch.object(module, 'digest_file', side_effect=mutate_after_output_hash):
            self.reject()
    def test_nonconflicting_nested_entries(self):
        self.delta['DALVETER_UNIFIED/folder/child']=b'x'; self.expected.update(self.delta); self.pack()
        self.assertTrue(restore(self.base,self.bundle,self.output)['content_verified'])

    def test_windows_reserved_names(self):
        for name in ('NUL.txt', 'CON', 'LPT1.dat', 'data.', 'data ', 'bad?name'):
            with self.subTest(name=name):
                self.delta['DALVETER_UNIFIED/'+name]=b'x'; self.expected.update(self.delta); self.pack(); self.reject()
                self.delta.pop('DALVETER_UNIFIED/'+name); self.expected.pop('DALVETER_UNIFIED/'+name)
    def test_path_depth_limit(self):
        self.delta['DALVETER_UNIFIED/'+'a/'*32+'b']=b'x'; self.expected.update(self.delta); self.pack(); self.reject()
    def test_path_segment_length_limit(self):
        self.delta['DALVETER_UNIFIED/'+'a'*256]=b'x'; self.expected.update(self.delta); self.pack(); self.reject()

if __name__=='__main__': unittest.main()
