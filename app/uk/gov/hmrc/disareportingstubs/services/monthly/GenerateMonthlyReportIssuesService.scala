/*
 * Copyright 2025 HM Revenue & Customs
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

package uk.gov.hmrc.disareportingstubs.services.monthly

import uk.gov.hmrc.disareportingstubs.models.monthly.*

import javax.inject.Singleton
import scala.math.BigDecimal.RoundingMode
import scala.util.Random

@Singleton
class GenerateMonthlyReportIssuesService {

  def generateResults(generateReportRequest: GenerateMonthlyReportRequest): Seq[MonthlyReturnResult] = {

    val oversubscribedResults =
      (0 until generateReportRequest.oversubscribed).map { _ =>
        MonthlyReturnResult(
          accountNumber = randomAccountNumber,
          nino = randomNino,
          issueIdentified = MonthlyIssueIdentifiedOverSubscribed(
            code = MonthlyIssueIdentified.OverSubscribedCode,
            overSubscribedAmount = randomBigDecimal
          )
        )
      }

    val traceAndMatchResults =
      (0 until generateReportRequest.traceAndMatch).map { _ =>
        MonthlyReturnResult(
          accountNumber = randomAccountNumber,
          nino = randomNino,
          issueIdentified = MonthlyIssueIdentifiedMessage(
            code = "UNABLE_TO_IDENTIFY_INVESTOR",
            message = "Unable To Identify Investor"
          )
        )
      }

    val failedEligibilityResults =
      (0 until generateReportRequest.failedEligibility).map { _ =>
        MonthlyReturnResult(
          accountNumber = randomAccountNumber,
          nino = randomNino,
          issueIdentified = MonthlyIssueIdentifiedMessage(
            code = "FAILED_ELIGIBILITY",
            message = "Failed Eligibility"
          )
        )
      }

    oversubscribedResults ++ traceAndMatchResults ++ failedEligibilityResults
  }

  def randomSixDigit: Int          = 100000 + Random.nextInt(899999)
  def randomBigDecimal: BigDecimal =
    BigDecimal(0.01 + Random.nextDouble() * 9999.99)
      .setScale(2, RoundingMode.HALF_UP)
  def randomNino: String           = s"AB${randomSixDigit}C"
  def randomAccountNumber: String  = s"100$randomSixDigit"

}
