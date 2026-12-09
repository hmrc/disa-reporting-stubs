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

package uk.gov.hmrc.disareportingstubs.testOnly.controllers.monthly

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{inOrder as mockitoInOrder, *}
import play.api.http.HeaderNames.CONTENT_TYPE
import play.api.http.MimeTypes.JSON
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.disareportingstubs.models.monthly.{MonthlyReportEvent, RegexZReferenceValidator}
import uk.gov.hmrc.disareportingstubs.repositories.monthly.{MonthlyReportEventRepository, MonthlyReportIssueRepository}
import uk.gov.hmrc.disareportingstubs.utils.monthly.MonthlyReportBaseUnitSpec

import java.util.Locale
import scala.concurrent.Future

class TestOnlyMonthlyReconciliationReportDataControllerSpec extends MonthlyReportBaseUnitSpec {

  private val reportEventRepository = mock[MonthlyReportEventRepository]
  private val reportIssueRepository = mock[MonthlyReportIssueRepository]
  private val controller            = new TestOnlyMonthlyReconciliationReportDataController(
    stubControllerComponents(),
    reportEventRepository,
    reportIssueRepository,
    new RegexZReferenceValidator
  )
  private val lowerCaseZReference   = validZReference.toLowerCase(Locale.ROOT)

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(reportEventRepository, reportIssueRepository)
  }

  private def request(zReferences: Seq[String]) =
    FakeRequest(POST, monthlyReportCleanupPath)
      .withHeaders(CONTENT_TYPE -> JSON)
      .withBody(Json.obj("zReferences" -> zReferences))

  "delete" should {
    "delete report issues and events for normalized Z-references" in {
      val sixDigitReference = "Z456789"
      val zReferences       = Seq(validZReference, sixDigitReference)
      val reportIds         = Seq(firstReportId, secondReportId)
      val reportEvents      = Seq(
        MonthlyReportEvent(firstReportId, validZReference),
        MonthlyReportEvent(secondReportId, sixDigitReference)
      )

      when(reportEventRepository.findByZReferences(zReferences)).thenReturn(Future.successful(reportEvents))
      when(reportIssueRepository.deleteByZReferences(zReferences)).thenReturn(Future.unit)
      when(reportIssueRepository.deleteByReportIds(reportIds)).thenReturn(Future.unit)
      when(reportEventRepository.deleteByZReferences(zReferences)).thenReturn(Future.unit)

      val result = controller.delete()(request(Seq(lowerCaseZReference, sixDigitReference, validZReference)))

      status(result) shouldBe NO_CONTENT
      val deletionOrder = mockitoInOrder(reportIssueRepository, reportEventRepository)
      deletionOrder.verify(reportIssueRepository).deleteByZReferences(zReferences)
      deletionOrder.verify(reportIssueRepository).deleteByReportIds(reportIds)
      deletionOrder.verify(reportEventRepository).deleteByZReferences(zReferences)
    }

    "delete tagged issues when there is no surviving report event" in {
      val zReferences = Seq(validZReference)

      when(reportEventRepository.findByZReferences(zReferences)).thenReturn(Future.successful(Seq.empty))
      when(reportIssueRepository.deleteByZReferences(zReferences)).thenReturn(Future.unit)
      when(reportIssueRepository.deleteByReportIds(Seq.empty)).thenReturn(Future.unit)
      when(reportEventRepository.deleteByZReferences(zReferences)).thenReturn(Future.unit)

      val result = controller.delete()(request(Seq(s" $lowerCaseZReference ")))

      status(result) shouldBe NO_CONTENT
      verify(reportIssueRepository).deleteByZReferences(zReferences)
      verify(reportIssueRepository).deleteByReportIds(Seq.empty)
      verify(reportEventRepository).deleteByZReferences(zReferences)
    }

    "return BadRequest when a Z-reference is invalid" in {
      val result = controller.delete()(request(Seq(validZReference, "Z12345678")))

      status(result) shouldBe BAD_REQUEST
      verify(reportEventRepository, never()).findByZReferences(any())
      verify(reportIssueRepository, never()).deleteByZReferences(any())
      verify(reportIssueRepository, never()).deleteByReportIds(any())
    }
  }
}
