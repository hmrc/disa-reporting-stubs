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

import org.mongodb.scala.model.Filters.{equal, in}
import org.mongodb.scala.model.*
import org.mongodb.scala.result.UpdateResult
import play.api.Logging
import uk.gov.hmrc.disareportingstubs.config.AppConfig
import uk.gov.hmrc.disareportingstubs.models.monthly.MonthlyReportEvent
import uk.gov.hmrc.mongo.MongoComponent
import uk.gov.hmrc.mongo.play.json.PlayMongoRepository

import java.util.concurrent.TimeUnit
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

private val zReferenceField       = "zReference"
private val createdAtField        = "createdAt"
private val createdAtTtlIndexName = "createdAt_ttl_index"

@Singleton
class MonthlyReportEventRepository @Inject() (mc: MongoComponent, appConfig: AppConfig)(implicit ec: ExecutionContext)
    extends PlayMongoRepository[MonthlyReportEvent](
      mongoComponent = mc,
      collectionName = "reportEventsByZReference",
      domainFormat = MonthlyReportEvent.format,
      indexes = Seq(
        IndexModel(Indexes.ascending(zReferenceField), IndexOptions().unique(true)),
        IndexModel(
          Indexes.ascending(createdAtField),
          IndexOptions()
            .name(createdAtTtlIndexName)
            .expireAfter(appConfig.monthlyReportTtlDays.toLong, TimeUnit.DAYS)
        )
      )
    )
    with Logging {

  def upsert(event: MonthlyReportEvent): Future[UpdateResult] = {

    val filter = equal(zReferenceField, event.zReference)

    logger.debug(s"Upserting report event for zRef=${event.zReference}")

    collection
      .replaceOne(
        filter = filter,
        replacement = event,
        options = ReplaceOptions().upsert(true)
      )
      .toFuture()
  }

  def find(zReference: String): Future[Option[MonthlyReportEvent]] =
    collection
      .find(equal(zReferenceField, zReference))
      .headOption()

  def findByZReferences(zReferences: Seq[String]): Future[Seq[MonthlyReportEvent]] =
    collection.find(in(zReferenceField, zReferences: _*)).toFuture()

  def deleteByZReferences(zReferences: Seq[String]): Future[Unit] =
    collection.deleteMany(in(zReferenceField, zReferences: _*)).toFuture().map(_ => ())
}
