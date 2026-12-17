# DALVETER: preserve exact inventory quantity input

- Tested app base #180 `c87d0f5e547262d86b87296fce059a0a794e55e2`, draft parent `a072d437ae80af66576d0a36da606a447af0390e`. Distinct from #77 planner due dates and #167 kit picker stock-versus-condition labels.
- Inventory item editor used `filter(Char::isDigit).take(7)` before checking positive numeric value. A signed or fractional paste could be confirmed as a different stock count, and long digit strings were truncated. This affects the source quantity consumed by kit readiness/packing. No real records used.
- Initial Compose RED tries neutral synthetic item editor, invalid pastes, full positive Int boundary and ordinary positive control. Exact source-only result PENDING. No production edit in RED.
