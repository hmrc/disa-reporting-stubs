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

package uk.gov.hmrc.disareportingstubs.services.monthly

import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.models.monthly.*
import uk.gov.hmrc.disareportingstubs.repositories.monthly.{MonthlyReportEventRepository, MonthlyReportIssueRepository}

import java.util.UUID
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class GenerateAndStoreMonthlyReportService @Inject() (
  reportEventRepository: MonthlyReportEventRepository,
  reportResultRepository: MonthlyReportIssueRepository,
  reportGenerator: GenerateMonthlyReportIssuesService,
  appConfig: AppConfig
)(implicit ec: ExecutionContext) {

  def generateAndStore(
    generateReportRequest: GenerateMonthlyReportRequest,
    zReference: String
  ): Future[Unit] = {

    val totalRequested =
      generateReportRequest.oversubscribed +
        generateReportRequest.traceAndMatch +
        generateReportRequest.failedEligibility

    if (totalRequested > appConfig.monthlyReportIssueLimit) {
      Future.failed(
        new IllegalArgumentException(
          s"[GenerateAndStoreMonthlyReportService][generateAndStore] Requested $totalRequested records which exceeds the maximum allowed of ${appConfig.monthlyReportIssueLimit}"
        )
      )
    } else {

      val reportId = UUID.randomUUID().toString

      val results: Seq[MonthlyReturnResult] =
        reportGenerator.generateResults(generateReportRequest)

      val event = MonthlyReportEvent(
        reportId = reportId,
        zReference = zReference
      )

      val documents = results.map { result =>
        MonthlyIssueDocument(
          reportId = reportId,
          accountNumber = result.accountNumber,
          nino = result.nino,
          issueIdentified = result.issueIdentified,
          zReference = Some(zReference)
        )
      }

      for {
        _ <- reportResultRepository.insertMany(documents)
        _ <- reportEventRepository.upsert(event)
      } yield ()
    }
  }
}
