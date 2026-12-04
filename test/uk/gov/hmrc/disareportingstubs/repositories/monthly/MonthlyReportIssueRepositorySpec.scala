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

package uk.gov.hmrc.disareportingstubs.repositories.monthly

import org.mongodb.scala.{ObservableFuture, SingleObservableFuture}
import play.api.libs.json.Json
import play.api.test.Helpers.await
import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.models.monthly.{MonthlyIssueDocument, MonthlyIssueIdentifiedMessage}
import uk.gov.hmrc.disareportingstubs.utils.monthly.MonthlyReportBaseUnitSpec
import uk.gov.hmrc.mongo.test.MongoSupport

import java.time.Instant
import java.time.temporal.ChronoUnit.MILLIS

class MonthlyReportIssueRepositorySpec extends MonthlyReportBaseUnitSpec with MongoSupport {

  lazy val repo = new MonthlyReportIssueRepository(mongoComponent, inject[AppConfig])

  private def resetCollection(): Unit = {
    await(repo.collection.drop().toFuture())
    await(repo.ensureIndexes())
  }

  val issue1: MonthlyIssueDocument =
    MonthlyIssueDocument(
      reportId = firstReportId,
      accountNumber = validAccountNumber,
      nino = "TESTNINO",
      issueIdentified = MonthlyIssueIdentifiedMessage(
        code = "UNABLE_TO_IDENTIFY_INVESTOR",
        message = "Unable To Identify Investor"
      ),
      createdAt = Instant.now().truncatedTo(MILLIS)
    )

  val issue2: MonthlyIssueDocument =
    issue1.copy(accountNumber = "100000002")

  val issue3: MonthlyIssueDocument =
    issue1.copy(
      reportId = secondReportId,
      accountNumber = "100000003"
    )

  "insertMany" should {

    "insert multiple report issues for a reportId" in {
      resetCollection()

      await(repo.insertMany(Seq(issue1, issue2)))

      val stored = await(repo.collection.find().toFuture())
      stored should contain theSameElementsAs Seq(issue1, issue2)
    }

    "do nothing when given an empty sequence" in {
      resetCollection()

      await(repo.insertMany(Seq.empty))

      val stored = await(repo.collection.find().toFuture())
      stored shouldBe empty
    }

  }

  "findByReportId" should {

    "return issues for the given reportId" in {
      resetCollection()

      await(repo.insertMany(Seq(issue1, issue2, issue3)))

      val results =
        await(repo.findByReportId(firstReportId, skip = 0, limit = 10))

      results should contain theSameElementsAs Seq(issue1, issue2)
    }

    "respect skip and limit parameters" in {
      resetCollection()

      val issues =
        (1 to 5).map { i =>
          issue1.copy(accountNumber = s"10000000$i")
        }

      await(repo.insertMany(issues))

      val results =
        await(repo.findByReportId(firstReportId, skip = 2, limit = 2))

      results.size shouldBe 2
    }

    "return empty sequence when no issues exist for the reportId" in {
      resetCollection()

      val results =
        await(repo.findByReportId("unknown-report", skip = 0, limit = 10))

      results shouldBe empty
    }

  }

  "countByReportId" should {

    "return the correct number of issues for a reportId" in {
      resetCollection()

      await(repo.insertMany(Seq(issue1, issue2, issue3)))

      val count =
        await(repo.countByReportId(firstReportId))

      count shouldBe 2
    }

    "return zero when no issues exist for the reportId" in {
      resetCollection()

      val count =
        await(repo.countByReportId("missing-report"))

      count shouldBe 0
    }
  }

  "deleteByReportIds" should {
    "delete only issues for the supplied report IDs" in {
      resetCollection()
      await(repo.insertMany(Seq(issue1, issue2, issue3)))

      await(repo.deleteByReportIds(Seq(firstReportId)))

      await(repo.countByReportId(firstReportId))  shouldBe 0
      await(repo.countByReportId(secondReportId)) shouldBe 1
    }
  }

  "deleteByZReferences" should {
    "delete all tagged issues for the supplied Z-references only" in {
      resetCollection()
      val firstOwnedIssue  = issue1.copy(zReference = Some(validZReference))
      val secondOwnedIssue = issue2.copy(reportId = "old-report", zReference = Some(validZReference))
      val otherOwnedIssue  = issue3.copy(zReference = Some(otherZReference))
      await(repo.insertMany(Seq(firstOwnedIssue, secondOwnedIssue, otherOwnedIssue, issue1)))

      await(repo.deleteByZReferences(Seq(validZReference)))

      val stored = await(repo.collection.find().toFuture())
      stored should contain theSameElementsAs Seq(otherOwnedIssue, issue1)
    }
  }

  "format" should {
    "read legacy documents with a string timestamp and no zReference" in {
      val legacyJson = Json.obj(
        "reportId"        -> issue1.reportId,
        "accountNumber"   -> issue1.accountNumber,
        "nino"            -> issue1.nino,
        "issueIdentified" -> issue1.issueIdentified,
        "createdAt"       -> issue1.createdAt.toString
      )

      legacyJson.as[MonthlyIssueDocument] shouldBe issue1
    }
  }
}
