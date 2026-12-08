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

package uk.gov.hmrc.disareportingstubs.controllers.monthly

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import play.api.Play.materializer
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.{AuthConnector, MissingBearerToken}
import uk.gov.hmrc.auth.core.retrieve.Credentials
import uk.gov.hmrc.disareportingstubs.models.monthly.*
import uk.gov.hmrc.disareportingstubs.services.monthly.{GenerateMonthlyReportIssuesService, RetrieveMonthlyReportService}
import uk.gov.hmrc.disareportingstubs.services.monthly.RetrieveMonthlyReportService.encodeCursor
import uk.gov.hmrc.disareportingstubs.utils.monthly.MonthlyReportBaseUnitSpec

import scala.concurrent.Future

class MonthlyReconciliationReportControllerSpec extends MonthlyReportBaseUnitSpec {
  private val retrieveReportService = mock[RetrieveMonthlyReportService]
  private val authConnector         = mock[AuthConnector]
  private val controller            = new MonthlyReconciliationReportController(
    stubControllerComponents(),
    retrieveReportService,
    new GenerateMonthlyReportIssuesService,
    authConnector
  )
  private val reportPath            = monthlyReportResultsPath(validZReference)

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(authConnector, retrieveReportService)
  }

  "getMonthlyReport" should {
    "generate reports for a reserved reference across reporting periods without checking credentials or querying Mongo" in {
      val zReference = "Z000000"
      Seq(validTaxYear -> validMonth, "2027-28" -> "JAN").foreach { case (taxYear, month) =>
        val request = FakeRequest(GET, s"/monthly/$zReference/$taxYear/$month/results")
        val result  = controller.getMonthlyReport(zReference, taxYear, month, None, 500)(request)

        status(result) shouldBe OK
        val report = contentAsJson(result).as[MonthlyReturnResultResponse]
        report.returnResults should have size 500
        report.nextCursor  shouldBe Some(encodeCursor(500))
      }
      verifyNoInteractions(authConnector, retrieveReportService)
    }

    "use stored results for a six-digit reference outside the reserved range" in {
      val zReference = "Z100000"
      val report     = MonthlyReturnResultResponse(Seq.empty, None)
      when(authConnector.authorise[Option[Credentials]](any(), any())(any(), any()))
        .thenReturn(Future.successful(None))
      when(retrieveReportService.getMonthlyReport(zReference, validTaxYear, validMonth, 0, 500))
        .thenReturn(Future.successful(Right(report)))

      val request = FakeRequest(GET, monthlyReportResultsPath(zReference))
      val result  = controller.getMonthlyReport(zReference, validTaxYear, validMonth, None, 500)(request)

      status(result)                                        shouldBe OK
      contentAsJson(result).as[MonthlyReturnResultResponse] shouldBe report
    }

    "page through a generated report without querying Mongo for a performance-test credential" in {
      when(authConnector.authorise[Option[Credentials]](any(), any())(any(), any()))
        .thenReturn(
          Future.successful(Some(Credentials(s"disa-returns-perf-test-$validZReference", "GovernmentGateway")))
        )
      val request   = FakeRequest(GET, reportPath)
      val firstPage = controller.getMonthlyReport(validZReference, validTaxYear, validMonth, None, 600)(request)

      status(firstPage) shouldBe OK
      val first = contentAsJson(firstPage).as[MonthlyReturnResultResponse]
      first.returnResults should have size 600
      first.nextCursor  shouldBe Some(encodeCursor(600))

      val finalPage =
        controller.getMonthlyReport(validZReference, validTaxYear, validMonth, first.nextCursor, 600)(request)
      status(finalPage) shouldBe OK
      val last = contentAsJson(finalPage).as[MonthlyReturnResultResponse]
      last.returnResults should have size 400
      last.nextCursor  shouldBe None

      val stalePage =
        controller.getMonthlyReport(validZReference, validTaxYear, validMonth, Some(encodeCursor(1000)), 600)(request)
      status(stalePage)                              shouldBe BAD_REQUEST
      (contentAsJson(stalePage) \ "code").as[String] shouldBe "INVALID_CURSOR"
      verifyNoInteractions(retrieveReportService)
    }

    "fall back to stored results when auth cannot resolve the credentials" in {
      when(authConnector.authorise[Option[Credentials]](any(), any())(any(), any()))
        .thenReturn(Future.failed(MissingBearerToken()))
      val issue  =
        MonthlyReturnResult(
          validAccountNumber,
          "AB123457C",
          MonthlyIssueIdentifiedMessage("FAILED_ELIGIBILITY", "Failed eligibility")
        )
      val report = MonthlyReturnResultResponse(Seq(issue), None)
      when(retrieveReportService.getMonthlyReport(validZReference, validTaxYear, validMonth, 0, 10))
        .thenReturn(Future.successful(Right(report)))

      val result =
        controller.getMonthlyReport(validZReference, validTaxYear, validMonth, None, 10)(FakeRequest(GET, reportPath))

      status(result)                                        shouldBe OK
      contentAsJson(result).as[MonthlyReturnResultResponse] shouldBe report
    }

    "return 500 when the repository fails" in {
      when(authConnector.authorise[Option[Credentials]](any(), any())(any(), any()))
        .thenReturn(Future.successful(None))
      when(retrieveReportService.getMonthlyReport(validZReference, validTaxYear, validMonth, 0, 10))
        .thenReturn(Future.failed(new RuntimeException("Mongo unavailable")))

      val result =
        controller.getMonthlyReport(validZReference, validTaxYear, validMonth, None, 10)(FakeRequest(GET, reportPath))

      status(result)                                 shouldBe INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ "code").as[String]    shouldBe "INTERNAL_SERVER_ERROR"
      (contentAsJson(result) \ "message").as[String] shouldBe "Failed with exception: Mongo unavailable"
    }
  }
}
