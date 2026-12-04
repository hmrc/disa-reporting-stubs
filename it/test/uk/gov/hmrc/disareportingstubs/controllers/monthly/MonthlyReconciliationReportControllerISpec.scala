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

import play.api.Application
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.disareportingstubs.models.monthly.*
import uk.gov.hmrc.disareportingstubs.monthly.MonthlyReportBaseISpec
import uk.gov.hmrc.disareportingstubs.services.monthly.RetrieveMonthlyReportService.encodeCursor

class MonthlyReconciliationReportControllerISpec extends MonthlyReportBaseISpec {
  override def fakeApplication(): Application =
    applicationBuilder.configure("play.http.router" -> "testOnlyDoNotUseInAppConf.Routes").build()

  private def generateReport(zReference: String): Unit = {
    val request = FakeRequest(POST, generateMonthlyReportPath(zReference))
      .withHeaders(authorizationHeader)
      .withJsonBody(Json.toJson(GenerateMonthlyReportRequest(1, 1, 1)))
    status(route(app, request).get) mustBe NO_CONTENT
  }

  "The reconciliation results route" should {
    val path = monthlyReportResultsPath(validZReference)

    "return every generated result through pagination and remove only the requested report on cleanup" in {
      generateReport(validZReference)
      generateReport(otherZReference)

      val unpaged        = route(app, FakeRequest(GET, path)).get
      status(unpaged) mustBe OK
      val completeReport = contentAsJson(unpaged).as[MonthlyReturnResultResponse]
      completeReport.returnResults must have size 3
      completeReport.nextCursor mustBe None

      val firstPage = route(app, FakeRequest(GET, s"$path?limit=2")).get
      status(firstPage) mustBe OK
      val first     = contentAsJson(firstPage).as[MonthlyReturnResultResponse]
      first.returnResults must have size 2
      first.nextCursor mustBe Some("b2Zmc2V0OjI")

      val finalPage = route(app, FakeRequest(GET, s"$path?cursor=${first.nextCursor.get}&limit=2")).get
      status(finalPage) mustBe OK
      val last      = contentAsJson(finalPage).as[MonthlyReturnResultResponse]
      last.nextCursor mustBe None
      first.returnResults ++ last.returnResults mustBe completeReport.returnResults
      (contentAsJson(finalPage) \ "totalRecords").toOption mustBe None
      (contentAsJson(finalPage) \ "nextCursor").toOption mustBe None

      val stale = route(app, FakeRequest(GET, s"$path?cursor=${encodeCursor(3)}&limit=2")).get
      status(stale) mustBe BAD_REQUEST
      (contentAsJson(stale) \ "code").as[String] mustBe "INVALID_CURSOR"

      val cleanup = FakeRequest(POST, monthlyReportCleanupPath)
        .withJsonBody(Json.obj("zReferences" -> Seq(validZReference)))
      status(route(app, cleanup).get) mustBe NO_CONTENT
      val deleted = route(app, FakeRequest(GET, path)).get
      status(deleted) mustBe NOT_FOUND
      contentAsJson(deleted).as[MonthlyReportErrorResponse] mustBe MonthlyReportErrorResponse("REPORT_NOT_FOUND", "Report not found")
      status(route(app, FakeRequest(GET, monthlyReportResultsPath(otherZReference))).get) mustBe OK
      status(route(app, cleanup).get) mustBe NO_CONTENT
    }

    "return 400 for an invalid cursor or a limit outside the supported range" in {
      val invalidCursor = route(app, FakeRequest(GET, s"$path?cursor=not-a-cursor")).get
      status(invalidCursor) mustBe BAD_REQUEST
      (contentAsJson(invalidCursor) \ "code").as[String] mustBe "INVALID_CURSOR"

      Seq(0, 1001).foreach { limit =>
        val invalidLimit = route(app, FakeRequest(GET, s"$path?limit=$limit")).get
        status(invalidLimit) mustBe BAD_REQUEST
        (contentAsJson(invalidLimit) \ "code").as[String] mustBe "BAD_REQUEST"
      }
    }

    "return the simulated 500 for Z1500" in {
      val result = route(app, FakeRequest(GET, monthlyReportResultsPath("Z1500"))).get

      status(result) mustBe INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ "code").as[String] mustBe "INTERNAL_SERVER_ERROR"
      (contentAsJson(result) \ "message").as[String] mustBe "Internal issue, try again later"
    }
  }
}
