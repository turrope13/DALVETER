# 047–050: persistent gear properties and trip review
047: optional unit mass in existing inventory JSON; packing defaults with temporary overrides.
048: user-entered expiry and next service dates; distinguish missing, overdue, today and within horizon.
049: catalogue and item editing/detail, warnings through planned end of outing.
050: preserve properties in backup export/restore, add tests and run offline lab.
Additive optional fields under snapshot_v1, no new permissions, preferences file or Room migration. Older versions ignore fields and downgrade editing is not lossless. Date horizon uses device local calendar dates. Dates apply to the inventory position, not individual lots. No automatic notifications or safety certification.
