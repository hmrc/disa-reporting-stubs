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

package uk.gov.hmrc.disareportingstubs.mappers.monthly

import uk.gov.hmrc.disareportingstubs.models.monthly.MonthlyReportErrorResponse

object MonthlyReportErrorMapper {
  private val invalidCursorCode = "INVALID_CURSOR"

  val badRequestError: MonthlyReportErrorResponse     = MonthlyReportErrorResponse("BAD_REQUEST", "Bad request")
  val reportNotFoundError: MonthlyReportErrorResponse =
    MonthlyReportErrorResponse("REPORT_NOT_FOUND", "Report not found")
  val invalidCursorError: MonthlyReportErrorResponse  = MonthlyReportErrorResponse(invalidCursorCode, invalidCursorCode)

  def issueLimitExceeded(limit: Int): MonthlyReportErrorResponse =
    MonthlyReportErrorResponse(
      code = "ISSUE_LIMIT_EXCEEDED",
      message =
        s"The maximum number of records that can be generated in a single request is $limit. Please reduce the number of requested records and try again."
    )

  def internalServerErr(message: String): MonthlyReportErrorResponse =
    MonthlyReportErrorResponse("INTERNAL_SERVER_ERROR", message)
}
