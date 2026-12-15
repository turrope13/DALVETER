# DALVETER Foundation 025
Ten offline shell tools. Use only a trusted quiescent root, trusted reference manifests, and a private TMPDIR outside the checked tree. No production writes, no automatic merge, no extraction of hostile archives. All checks are local source/tooling checks, not Android compile, vulnerability scan, or release approval.
- run_audit.sh: catalog.toml registry.tsv gradle.zip wrapper.jar
- manifest_merge_plan.sh: base.sha256 left.sha256 right.sha256
- verify_manifest_files.sh: root manifest.sha256 (listed bytes)
- verify_complete_tree.sh: root full_manifest.sha256 (file set, no special entries, byte equality)
- regression_baseline.sh: trusted_project_root full_manifest gradle_zip resources.tsv
- webp_envelope.sh: image.webp (header and first chunk envelope)
- resource_hash_audit.sh: root integrated.tsv (historical resource paths/hashes)
Manifest format is lowercase SHA256, two spaces, ./relative/path; supported portable ASCII path subset. Empty trees unsupported. Direct symlink roots rejected by the tree and resource tools, but ancestor trust and no concurrent mutation are preconditions. Empty directories, metadata and user backups are not checked. SHA256 integrity is not authenticity. Use a separately retained trusted archive digest.
