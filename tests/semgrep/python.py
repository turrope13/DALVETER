import yaml

def exercise(data, loader):
    # ruleid: unsafe-yaml-load
    yaml.load(data, Loader=yaml.UnsafeLoader)
    # ruleid: unsafe-yaml-load
    yaml.load(data, Loader=yaml.Loader)
    # ruleid: unsafe-yaml-load
    yaml.load(data, Loader=loader)
    # ok: unsafe-yaml-load
    yaml.load(data, Loader=yaml.BaseLoader)
    # ok: unsafe-yaml-load
    yaml.safe_load(data)
