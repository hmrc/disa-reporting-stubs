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

import jakarta.inject.{Inject, Singleton}
import play.api.libs.json.JsValue
import play.api.mvc.{Action, ControllerComponents}
import uk.gov.hmrc.disareportingstubs.models.monthly.ZReferenceValidator
import uk.gov.hmrc.disareportingstubs.repositories.monthly.{MonthlyReportEventRepository, MonthlyReportIssueRepository}
import uk.gov.hmrc.play.bootstrap.backend.controller.BackendController

import scala.concurrent.{ExecutionContext, Future}

@Singleton
class TestOnlyMonthlyReconciliationReportDataController @Inject() (
  cc: ControllerComponents,
  reportEventRepository: MonthlyReportEventRepository,
  reportIssueRepository: MonthlyReportIssueRepository,
  zReferenceValidator: ZReferenceValidator
)(implicit ec: ExecutionContext)
    extends BackendController(cc) {

  def delete(): Action[JsValue] = Action.async(parse.json) { request =>
    (request.body \ "zReferences").validate[Seq[String]].asOpt match {
      case Some(zReferences) if zReferences.nonEmpty =>
        val normalised = zReferences.map(zReferenceValidator.normalise)

        if (normalised.exists(_.isEmpty)) {
          Future.successful(BadRequest)
        } else {
          val normalizedZReferences = normalised.flatten.distinct

          for {
            reportEvents <- reportEventRepository.findByZReferences(normalizedZReferences)
            _            <- reportIssueRepository.deleteByZReferences(normalizedZReferences)
            _            <- reportIssueRepository.deleteByReportIds(reportEvents.map(_.reportId))
            _            <- reportEventRepository.deleteByZReferences(normalizedZReferences)
          } yield NoContent
        }
      case _                                         => Future.successful(BadRequest)
    }
  }
}
