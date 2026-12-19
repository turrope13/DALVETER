# DOT ULTRA 014: Inspect only the requested plan's Safety link

Base `4984967ed573c82ef5d868c35bfabdf26003bc71`; private lab; changes for draft #437. Budget 0 ₽.

The expedition review calls confirmedSafetyLink for one plan, but previously created both owner/type and type/target indexes on every check. Use a single scan and remember only the matching target; keep reverse ownership lookup and mutation paths unchanged. Absent, unreadable, malformed and ambiguous results retain the prior semantics. This is data presence reporting, not a safety certification; no reminder or alert behavior changes.

RED against unmodified code: 6,000 link reads for the 3,000-row cap. GREEN: 3,000 link reads, no full indexes constructed, 43/43 host scenarios including 600 deterministic comparisons to independently filtered results, and existing reverse lookup and mutation controls. This counts reads, not phone latency, memory bytes or battery. One Android JVM regression added, pending CI.
