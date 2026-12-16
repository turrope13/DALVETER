# NATIVE-ANDROID-VALIDATION-003

Run 49726095902 failed at workflow parsing before creating jobs. Inspection of committed YAML showed accidental duplication of the workflow suffix within the shell regex, caused by replacement-string expansion. Restore from d625e5cf and insert toolchain block using literal callback replacement. Checked unique named steps and intact regex/argument in generated text. Actual GitHub workflow execution pending. No C++ compilation claimed. Parallel UI run untouched.
