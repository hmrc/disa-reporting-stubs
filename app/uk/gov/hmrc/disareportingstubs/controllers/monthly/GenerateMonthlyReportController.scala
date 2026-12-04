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

import play.api.Logging
import play.api.libs.json.*
import play.api.mvc.*
import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.mappers.monthly.MonthlyReportErrorMapper.{internalServerErr, issueLimitExceeded}
import uk.gov.hmrc.disareportingstubs.models.monthly.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareportingstubs.services.monthly.GenerateAndStoreMonthlyReportService
import uk.gov.hmrc.play.bootstrap.controller.WithJsonBody

import javax.inject.{Inject, Singleton}
import scala.concurrent.ExecutionContext

@Singleton
class GenerateMonthlyReportController @Inject() (
  generateAndStoreReportService: GenerateAndStoreMonthlyReportService,
  authorizationFilter: MonthlyReportAuthorizationFilter,
  cc: ControllerComponents,
  appConfig: AppConfig
)(implicit ec: ExecutionContext)
    extends AbstractController(cc)
    with WithJsonBody
    with Logging {

  private val createLogContext = "[GenerateMonthlyReportController][create]"

  def create(zReference: String): Action[JsValue] =
    (Action andThen authorizationFilter).async(parse.json) { implicit request =>
      withJsonBody[GenerateMonthlyReportRequest] { generateReport =>
        generateAndStoreReportService
          .generateAndStore(generateReport, zReference)
          .map { _ =>
            logger.info(
              s"$createLogContext Generated and stored report for IM ref: [$zReference]"
            )
            NoContent
          }
          .recover {
            case _: IllegalArgumentException =>
              logger.info(
                s"$createLogContext ISSUE_LIMIT_EXCEEDED - Failed to generate and store report for IM ref: [$zReference]"
              )
              BadRequest(Json.toJson(issueLimitExceeded(appConfig.monthlyReportIssueLimit)))
            case ex                          =>
              logger.error(
                s"$createLogContext Failed to generate and store report for IM ref: [$zReference]"
              )
              InternalServerError(Json.toJson(internalServerErr(ex.getMessage)))
          }
      }
    }
}
