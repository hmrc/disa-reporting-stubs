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

import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import org.mongodb.scala.result.UpdateResult
import play.api.test.Helpers.await
import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.models.monthly.{GenerateMonthlyReportRequest, MonthlyIssueDocument}
import uk.gov.hmrc.disareportingstubs.repositories.monthly.{MonthlyReportEventRepository, MonthlyReportIssueRepository}
import uk.gov.hmrc.disareportingstubs.utils.monthly.MonthlyReportBaseUnitSpec

import scala.concurrent.Future

class GenerateAndStoreMonthlyReportServiceSpec extends MonthlyReportBaseUnitSpec {

  private val reportEventRepository = mock[MonthlyReportEventRepository]
  private val reportIssueRepository = mock[MonthlyReportIssueRepository]
  private val appConfig             = mock[AppConfig]
  private val request               = GenerateMonthlyReportRequest(1, 0, 0)
  private val service               = new GenerateAndStoreMonthlyReportService(
    reportEventRepository,
    reportIssueRepository,
    new GenerateMonthlyReportIssuesService,
    appConfig
  )

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(reportEventRepository, reportIssueRepository, appConfig)
    when(appConfig.monthlyReportIssueLimit).thenReturn(10)
  }

  "generateAndStore" should {
    "tag every generated issue with its owning Z-reference" in {
      when(reportEventRepository.upsert(any())).thenReturn(Future.successful(mock[UpdateResult]))
      when(reportIssueRepository.insertMany(any())).thenReturn(Future.unit)

      await(service.generateAndStore(request, validZReference))

      val documents = ArgumentCaptor.forClass(classOf[Seq[MonthlyIssueDocument]])
      verify(reportIssueRepository).insertMany(documents.capture())
      documents.getValue                   should have size 1
      documents.getValue.head.zReference shouldBe Some(validZReference)
    }

    "leave the report event unchanged when inserting issues fails" in {
      val failure = new RuntimeException("Mongo insert failed")
      when(reportIssueRepository.insertMany(any())).thenReturn(Future.failed(failure))

      service.generateAndStore(request, validZReference).failed.futureValue shouldBe failure
      verify(reportEventRepository, never()).upsert(any())
    }
  }
}
