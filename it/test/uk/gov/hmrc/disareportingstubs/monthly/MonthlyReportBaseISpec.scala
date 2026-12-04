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

package uk.gov.hmrc.disareportingstubs.monthly

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import uk.gov.hmrc.auth.core.AuthConnector
import uk.gov.hmrc.auth.core.retrieve.Credentials
import uk.gov.hmrc.disareportingstubs.BaseISpec
import uk.gov.hmrc.disareportingstubs.repositories.monthly.{MonthlyReportEventRepository, MonthlyReportIssueRepository}
import uk.gov.hmrc.disareportingstubs.utils.monthly.MonthlyReportingTestData

import scala.concurrent.Future

trait MonthlyReportBaseISpec extends BaseISpec with MonthlyReportingTestData {
  protected lazy val monthlyReportEventRepository: MonthlyReportEventRepository = inject[MonthlyReportEventRepository]
  protected lazy val monthlyReportIssueRepository: MonthlyReportIssueRepository = inject[MonthlyReportIssueRepository]

  override protected def applicationBuilder: GuiceApplicationBuilder = {
    val auth = mock[AuthConnector]
    when(auth.authorise[Option[Credentials]](any(), any())(any(), any())).thenReturn(Future.successful(None))

    super.applicationBuilder.overrides(bind[AuthConnector].toInstance(auth))
  }
}
