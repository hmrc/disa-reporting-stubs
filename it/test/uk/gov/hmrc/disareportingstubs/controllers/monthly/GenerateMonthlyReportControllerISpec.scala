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

import org.bson.BsonType
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.mongodb.scala.SingleObservableFuture
import org.mongodb.scala.model.Filters
import org.scalatest.matchers.should.Matchers.*
import play.api.http.HeaderNames.CONTENT_TYPE
import play.api.http.MimeTypes.JSON
import play.api.inject.bind
import play.api.libs.json.{JsValue, Json}
import play.api.test.Helpers.*
import play.api.test.*
import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.models.monthly.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareportingstubs.monthly.MonthlyReportBaseISpec
import uk.gov.hmrc.disareportingstubs.services.monthly.GenerateAndStoreMonthlyReportService

import scala.concurrent.Future

class GenerateMonthlyReportControllerISpec extends MonthlyReportBaseISpec {

  val createReportEndpoint = generateMonthlyReportPath(validZReference)
  val mockGenerateAndStoreReportService: GenerateAndStoreMonthlyReportService = mock[GenerateAndStoreMonthlyReportService]

  val invalidPayload: JsValue = Json.parse(
    """{
      |  "oversubscribed": "two",
      |  "traceAndMatch": 1
      |}""".stripMargin
  )

  "POST /monthly/:zReference/reconciliation" should {

    "create a report event and associated report issues for a valid request" in {

      await(monthlyReportEventRepository.collection.drop().toFuture())
      await(monthlyReportIssueRepository.collection.drop().toFuture())

      val request = FakeRequest(POST, createReportEndpoint)
        .withHeaders(authorizationHeader, CONTENT_TYPE -> JSON)
        .withJsonBody(validReportPayload)

      val result = route(app, request).get

      status(result) mustBe NO_CONTENT

      val event = await(
        monthlyReportEventRepository.find(validZReference)
      )

      event.isDefined shouldBe true

      event.get.zReference shouldBe validZReference
      val reportId = event.get.reportId

      val issues =
        await(monthlyReportIssueRepository.findByReportId(reportId, skip = 0, limit = 20))

      issues.size shouldBe 4

      issues.foreach(_.reportId shouldBe reportId)

      val storedAsDate = Filters.`type`("createdAt", BsonType.DATE_TIME)
      await(monthlyReportEventRepository.collection.countDocuments(storedAsDate).toFuture()) shouldBe 1L
      await(monthlyReportIssueRepository.collection.countDocuments(storedAsDate).toFuture()) shouldBe 4L
    }

    "return 400 BadRequest when the payload is invalid JSON" in {

      val request = FakeRequest(POST, createReportEndpoint)
        .withHeaders(authorizationHeader)
        .withJsonBody(invalidPayload)

      val result = route(app, request).get

      status(result) mustBe BAD_REQUEST
    }

    "return 400 BadRequest when the payload exceeds the issues limit for a given report" in {
      val overLimitPayload: JsValue = Json.parse(
        """{
          |  "oversubscribed": 2000,
          |  "traceAndMatch": 0,
          |  "failedEligibility": 1
          |}""".stripMargin
      )
      val request = FakeRequest(POST, createReportEndpoint)
        .withHeaders(authorizationHeader)
        .withJsonBody(overLimitPayload)

      val result = route(app, request).get

      status(result) mustBe BAD_REQUEST
      (contentAsJson(result) \ "code").as[String] shouldBe "ISSUE_LIMIT_EXCEEDED"
      val reportIssueLimit = inject[AppConfig].monthlyReportIssueLimit
      (contentAsJson(result) \ "message").as[
        String
      ] shouldBe s"The maximum number of records that can be generated in a single request is $reportIssueLimit. Please reduce the number of requested records and try again."
    }

    "return 403 Forbidden when Authorization header is missing" in {

      val request = FakeRequest(POST, createReportEndpoint)
        .withJsonBody(validReportPayload)

      val result = route(app, request).get

      status(result) mustBe FORBIDDEN
      (contentAsJson(result) \ "message").asOpt[String] mustBe
        Some("Missing required bearer token")
    }

    "return 500 InternalServerError when service fails (mocked)" in {

      when(
        mockGenerateAndStoreReportService
          .generateAndStore(
            any[GenerateMonthlyReportRequest](),
            any[String]()
          )
      ).thenReturn(
        Future.failed(new RuntimeException("Mongo insert failed"))
      )

      val mockApp = applicationBuilder
        .overrides(bind[GenerateAndStoreMonthlyReportService].toInstance(mockGenerateAndStoreReportService))
        .build()

      running(mockApp) {

        val request = FakeRequest(POST, createReportEndpoint)
          .withHeaders(authorizationHeader)
          .withJsonBody(validReportPayload)

        val result = route(mockApp, request).get

        status(result) mustBe INTERNAL_SERVER_ERROR
        (contentAsJson(result) \ "code").as[String] mustBe "INTERNAL_SERVER_ERROR"
        (contentAsJson(result) \ "message").as[String] must include("Mongo insert failed")
      }
    }
  }
}
