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

import play.api.Logging
import play.api.libs.json.Json
import play.api.mvc.*
import uk.gov.hmrc.auth.core.retrieve.Credentials
import uk.gov.hmrc.auth.core.retrieve.v2.Retrievals.credentials
import uk.gov.hmrc.auth.core.{AuthConnector, AuthorisedFunctions}
import uk.gov.hmrc.disareportingstubs.mappers.monthly.MonthlyReportErrorMapper.*
import uk.gov.hmrc.disareportingstubs.models.monthly.{GenerateMonthlyReportRequest, MonthlyReturnResultResponse}
import uk.gov.hmrc.disareportingstubs.services.monthly.{GenerateMonthlyReportIssuesService, RetrieveMonthlyReportService}
import uk.gov.hmrc.disareportingstubs.services.monthly.RetrieveMonthlyReportService.{decodeCursor, encodeCursor}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.backend.controller.BackendController
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

@Singleton
class MonthlyReconciliationReportController @Inject() (
  cc: ControllerComponents,
  retrieveReportService: RetrieveMonthlyReportService,
  reportIssuesService: GenerateMonthlyReportIssuesService,
  val authConnector: AuthConnector
)(implicit ec: ExecutionContext)
    extends BackendController(cc)
    with AuthorisedFunctions
    with Logging {

  private val perfTestCredIdPrefix = "disa-returns-perf-test"
  private val perfTestZReference   = "Z0[0-9]{7}".r
  private val perfTestTotalRecords = 1000
  private val maxLimit             = 1000
  private val retrievalLogContext  = "[MonthlyReconciliationReportController][nonPerfTestReport]"

  def getMonthlyReport(
    zReference: String,
    taxYear: String,
    month: String,
    cursor: Option[String],
    limit: Int
  ): Action[AnyContent] = Action.async { implicit request =>
    cursor.fold(Option(0))(decodeCursor) match {
      case None                                                   => Future.successful(BadRequest(Json.toJson(invalidCursorError)))
      case Some(_) if limit < 1 || limit > maxLimit               => Future.successful(BadRequest(Json.toJson(badRequestError)))
      case Some(offset) if perfTestZReference.matches(zReference) =>
        Future.successful(perfTestMonthlyReport(zReference, offset, limit, cursor.nonEmpty))
      case Some(offset)                                           =>
        implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequest(request)
        authorised()
          .retrieve(credentials) {
            case Some(Credentials(credId, _)) if credId.startsWith(perfTestCredIdPrefix) =>
              Future.successful(perfTestMonthlyReport(zReference, offset, limit, cursor.nonEmpty))
            case _                                                                       =>
              nonPerfTestReport(zReference, taxYear, month, offset, limit)
          }
          .recoverWith { case NonFatal(_) =>
            nonPerfTestReport(zReference, taxYear, month, offset, limit)
          }
    }
  }

  private def nonPerfTestReport(
    zReference: String,
    taxYear: String,
    month: String,
    offset: Int,
    limit: Int
  ): Future[Result] =
    if (zReference == "Z1500") {
      Future.successful(
        InternalServerError(Json.toJson(internalServerErr("Internal issue, try again later")))
      )
    } else {
      retrieveReportService
        .getMonthlyReport(zReference, taxYear, month, offset, limit)
        .map {
          case Right(response)                                      =>
            logger.info(
              s"$retrievalLogContext Successful retrieval of monthly report for IM ref: [$zReference] for [$month][$taxYear]"
            )
            Ok(Json.toJson(response))
          case Left(error) if error.code == invalidCursorError.code =>
            BadRequest(Json.toJson(error))
          case Left(error)                                          =>
            logger.warn(
              s"$retrievalLogContext ${error.code} for IM ref: [$zReference] for [$month][$taxYear]: ${error.message}"
            )
            NotFound(Json.toJson(error))
        }
        .recover { case ex =>
          logger.error(
            s"Unexpected error retrieving monthly report for IM ref: [$zReference] for [$month][$taxYear] with: [${ex.getMessage}]"
          )
          InternalServerError(
            Json.toJson(internalServerErr(s"Failed with exception: ${ex.getMessage}"))
          )
        }
    }

  private def perfTestMonthlyReport(zReference: String, offset: Int, limit: Int, isContinuation: Boolean): Result = {
    logger.info(
      s"[MonthlyReconciliationReportController][getMonthlyReport] Returning generated report for IM ref: [$zReference], skipping Mongo"
    )
    if (isContinuation && offset >= perfTestTotalRecords) {
      BadRequest(Json.toJson(invalidCursorError))
    } else {
      val recordCount = limit.min(perfTestTotalRecords - offset)
      val results     = reportIssuesService.generateResults(GenerateMonthlyReportRequest(recordCount, 0, 0))
      val nextCursor  = Option.when(offset + recordCount < perfTestTotalRecords)(encodeCursor(offset + recordCount))
      Ok(Json.toJson(MonthlyReturnResultResponse(results, nextCursor)))
    }
  }
}
