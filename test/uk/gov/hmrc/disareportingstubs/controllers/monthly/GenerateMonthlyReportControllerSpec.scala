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

package uk.gov.hmrc.disareportingstubs.controllers.monthly

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import play.api.http.HeaderNames.CONTENT_TYPE
import play.api.http.MimeTypes.JSON
import play.api.libs.json.{JsValue, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers._
import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.services.monthly.GenerateAndStoreMonthlyReportService
import uk.gov.hmrc.disareportingstubs.utils.monthly.MonthlyReportBaseUnitSpec

import scala.concurrent.Future

class GenerateMonthlyReportControllerSpec extends MonthlyReportBaseUnitSpec {

  private val mockGenerateAndStoreReportService = mock[GenerateAndStoreMonthlyReportService]
  private val mockAppConfig                     = mock[AppConfig]

  private val controller = new GenerateMonthlyReportController(
    mockGenerateAndStoreReportService,
    new MonthlyReportAuthorizationFilter,
    stubControllerComponents(),
    mockAppConfig
  )

  private val invalidPayload: JsValue = Json.parse(
    """{
      | "oversubscribed": "two"
      |}""".stripMargin
  )

  private def jsonPostRequest(body: JsValue) =
    FakeRequest(POST, "/")
      .withHeaders(CONTENT_TYPE -> JSON, authorizationHeader)
      .withBody(body)

  "create" should {

    "return 204 NoContent when report generation succeeds" in {
      when(mockGenerateAndStoreReportService.generateAndStore(any(), any()))
        .thenReturn(Future.successful(()))

      val result = controller.create(validZReference)(jsonPostRequest(validReportPayload))

      status(result)          shouldBe NO_CONTENT
      contentAsString(result) shouldBe ""
    }

    "return 500 InternalServerError when service fails" in {
      when(mockGenerateAndStoreReportService.generateAndStore(any(), any()))
        .thenReturn(Future.failed(new RuntimeException("Mongo failure")))

      val result = controller.create(validZReference)(jsonPostRequest(validReportPayload))

      status(result)                               shouldBe INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ "message").as[String] should include("Mongo failure")
    }

    "return 400 BadRequest when payload is invalid" in {
      val result = controller.create(validZReference)(jsonPostRequest(invalidPayload))

      status(result) shouldBe BAD_REQUEST
    }
  }
}
