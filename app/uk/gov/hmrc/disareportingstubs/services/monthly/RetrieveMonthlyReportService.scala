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

import uk.gov.hmrc.disareportingstubs.mappers.monthly.MonthlyReportErrorMapper.{invalidCursorError, reportNotFoundError}
import uk.gov.hmrc.disareportingstubs.models.monthly.*
import uk.gov.hmrc.disareportingstubs.repositories.monthly.{MonthlyReportEventRepository, MonthlyReportIssueRepository}
import uk.gov.hmrc.disareportingstubs.services.monthly.RetrieveMonthlyReportService.encodeCursor

import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try

@Singleton
class RetrieveMonthlyReportService @Inject() (
  reportEventRepository: MonthlyReportEventRepository,
  reportIssueRepository: MonthlyReportIssueRepository
)(implicit ec: ExecutionContext) {

  def getMonthlyReport(
    zReference: String,
    year: String,
    month: String,
    offset: Int,
    limit: Int
  ): Future[Either[MonthlyReportErrorResponse, MonthlyReturnResultResponse]] =
    reportEventRepository.find(zReference).flatMap {
      case None =>
        Future.successful(Left(reportNotFoundError))

      case Some(event) =>
        reportIssueRepository.countByReportId(event.reportId).flatMap { total =>
          val isCursorOutOfBounds = offset > 0 && offset >= total
          if (isCursorOutOfBounds) Future.successful(Left(invalidCursorError))
          else
            reportIssueRepository.findByReportId(event.reportId, offset, limit).map { issues =>
              val results = issues.map { issue =>
                MonthlyReturnResult(
                  accountNumber = issue.accountNumber,
                  nino = issue.nino,
                  issueIdentified = issue.issueIdentified
                )
              }

              Right(
                MonthlyReturnResultResponse(
                  returnResults = results,
                  nextCursor = Option.when(offset + results.size < total)(encodeCursor(offset + results.size))
                )
              )
            }
        }
    }
}

object RetrieveMonthlyReportService {
  private val cursorPrefix = "offset:"

  def encodeCursor(offset: Int): String =
    Base64.getUrlEncoder.withoutPadding.encodeToString(
      s"$cursorPrefix$offset".getBytes(StandardCharsets.UTF_8)
    )

  def decodeCursor(cursor: String): Option[Int] =
    Try {
      val decoded = new String(
        Base64.getUrlDecoder.decode(cursor),
        StandardCharsets.UTF_8
      )
      if (decoded.startsWith(cursorPrefix)) decoded.drop(cursorPrefix.length).toInt else -1
    }.toOption
      .filter(_ >= 0)
}
