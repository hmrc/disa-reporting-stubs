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

package uk.gov.hmrc.disareportingstubs.models.monthly

import play.api.libs.json.*

sealed trait MonthlyIssueIdentified {
  def code: String
}

case class MonthlyIssueIdentifiedMessage(
  code: String,
  message: String
) extends MonthlyIssueIdentified

case class MonthlyIssueIdentifiedOverSubscribed(
  code: String,
  overSubscribedAmount: BigDecimal
) extends MonthlyIssueIdentified

object MonthlyIssueIdentified {
  private[disareportingstubs] val OverSubscribedCode = "OVER_SUBSCRIBED"

  implicit val messageFormat: OFormat[MonthlyIssueIdentifiedMessage] =
    Json.format[MonthlyIssueIdentifiedMessage]

  implicit val overSubscribedFormat: OFormat[MonthlyIssueIdentifiedOverSubscribed] =
    Json.format[MonthlyIssueIdentifiedOverSubscribed]

  implicit val format: Format[MonthlyIssueIdentified] = new Format[MonthlyIssueIdentified] {
    override def reads(json: JsValue): JsResult[MonthlyIssueIdentified] =
      (json \ "code").validate[String].flatMap {
        case OverSubscribedCode => json.validate[MonthlyIssueIdentifiedOverSubscribed]
        case _                  => json.validate[MonthlyIssueIdentifiedMessage]
      }

    override def writes(issue: MonthlyIssueIdentified): JsValue = issue match {
      case overSubscribed: MonthlyIssueIdentifiedOverSubscribed => overSubscribedFormat.writes(overSubscribed)
      case message: MonthlyIssueIdentifiedMessage               => messageFormat.writes(message)
    }
  }
}
