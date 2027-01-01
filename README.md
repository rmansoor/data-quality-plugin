# data-quality-plugin: Data Quality Rules and Schema Drift Guard for PDI

Two steps in PDI's **Data Quality** category. Pure Java, no dependencies.

## Data Quality Rules
Checks every row against a rules table and adds `dq_status` (PASS / WARN / FAIL) and `dq_failed_rules`. Rows are
passed on, not dropped: route them with Filter Rows. Per-rule failure counts are logged at the end.

| Check | Parameters |
|---|---|
| `not_null` | — |
| `unique` | — (exact, in memory) |
| `range` | min / max (either may be empty; dates as `yyyy-MM-dd`) |
| `regex` | Java pattern, whole value must match |
| `in_list` | `a,b,c` |
| `length` | min / max characters |
| `compare_field` | operator (`=`, `<>`, `<`, `<=`, `>`, `>=`) / other field |

Each rule has severity ERROR (→ FAIL) or WARNING (→ WARN). Nulls pass every check except `not_null`.
**Quality gate:** set a maximum % of FAIL rows to fail the transformation when a feed is too dirty.
Configuration mistakes (unknown field, bad regex, invalid bound) are reported before any row is processed.

## Schema Drift Guard
Compares the incoming fields with an approved contract (name, PDI type or any, required) **before any row passes**.
Get fields captures the current layout as the contract. Actions: missing required field FAIL/WARN; type change
FAIL/WARN/IGNORE; unexpected field IGNORE/WARN/FAIL/DROP (DROP removes it from the stream). Names match
case-insensitively. On FAIL the transformation stops and nothing reaches the next step.

## Sample
`samples/validate-incoming-orders.ktr` (needs parquet-plugin): schema contract → rules → validated vs. issue files,
with a 5% gate. On the sample orders: 30,000 lines, 341 FAIL (80 missing customer, 162 bad quantity, 99 missing
price), matching the injected defects.

## Plugin package (.hpk)

CI also builds `data-quality-plugin-<version>.hpk`, the package the Helix Plugin Manager installs (`pdi-plugins install`, Tray,
the Helix server). Its manifest is [helix-plugin.json](helix-plugin.json); the build writes the version into it. The
`kettle-lines` job checks that the plugin compiles to the same classes against every Kettle line the manifest names
(9.4, 10.1, 11.1), so one package serves them all. The package is kept with the build artifacts only; it is not
published or signed yet.

<!-- CWDI-608 probe: docs-only change, do not merge -->
