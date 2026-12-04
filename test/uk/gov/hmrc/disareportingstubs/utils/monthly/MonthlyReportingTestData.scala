/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.disareportingstubs.utils.monthly

import play.api.http.HeaderNames.AUTHORIZATION
import play.api.libs.json.{JsObject, Json}

trait MonthlyReportingTestData {
  protected val validZReference: String    = "Z1234"
  protected val otherZReference: String    = "Z5678"
  protected val validTaxYear: String       = "2025-26"
  protected val validMonth: String         = "APR"
  protected val firstReportId: String      = "report-1"
  protected val secondReportId: String     = "report-2"
  protected val validAccountNumber: String = "100000001"

  protected val authorizationHeader: (String, String) = AUTHORIZATION -> "Bearer token"
  protected val validReportPayload: JsObject          =
    Json.obj("oversubscribed" -> 2, "traceAndMatch" -> 1, "failedEligibility" -> 1)

  protected val monthlyReportCleanupPath: String = "/test-only/reconciliation-report-data/cleanup"

  protected def generateMonthlyReportPath(zReference: String): String =
    s"/monthly/$zReference/reconciliation"

  protected def monthlyReportResultsPath(zReference: String): String =
    s"/monthly/$zReference/$validTaxYear/$validMonth/results"
}
