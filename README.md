
# disa-reporting-stubs

This service simulates HIP reconciliation report retrieval for [disa-reporting](https://github.com/hmrc/disa-reporting).
[disa-returns-test-support-api](https://github.com/hmrc/disa-returns-test-support-api) uses it to generate test reports.
It uses MongoDB and runs on port `12109` locally.

## Retrieve a reconciliation report

```http
GET /monthly/:zReference/:taxYear/:month/results?cursor=:cursor&limit=:limit
```

Generate a report first using the Test Support API or the stub POST below. A successful response contains
`returnResults` and includes `nextCursor` only when another page is available. Use the returned raw `nextCursor` for
the next request. Omit `cursor` for the first page. `limit` defaults to 200 and accepts 1 to 1000.

Invalid pagination returns `400`; a missing report returns `404 REPORT_NOT_FOUND`; `Z1500` simulates a `500`.
Z-references `Z000000` to `Z099999` are reserved for the Returns performance suite in any reporting period.
They receive generated results without a stored report, as do requests authenticated directly with Returns
performance-test credentials.

## Generate a reconciliation report

```http
POST /monthly/:zReference/reconciliation
Authorization: Bearer <token>
Content-Type: application/json
```

```json
{"oversubscribed": 2, "traceAndMatch": 1, "failedEligibility": 1}
```

The fields specify how many issues of each kind to generate. A successful request returns `204` and replaces the
current report for that Z-reference. Reports expire after three days by default (`monthly.report-ttl-days`). A total
over `monthly.report-issue-limit` (2000 by default) returns `400 ISSUE_LIMIT_EXCEEDED`; a missing Authorization header
returns `403`.

## Clean up reconciliation report data

Service Manager enables this route for the `DISA_REPORTING_STUBS` binary. When running directly with sbt,
use `sbt -Dapplication.router=testOnlyDoNotUseInAppConf.Routes run`.

```http
POST /test-only/reconciliation-report-data/cleanup
Content-Type: application/json
```

```json
{"zReferences": ["Z1000", "Z1001"]}
```

The endpoint normalizes and deduplicates Z-references, then deletes their issues and report events. It returns `204`
on success or `400` for an empty or invalid body. Run it outside active traffic for those Z-references.


### License

This code is open source software licensed under the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html").
