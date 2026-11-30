package zoshyt.journal

import java.sql.SQLException
import java.util.UUID

import doobie.implicits.*
import doobie.postgres.implicits.*
import doobie.{ConnectionIO, Transactor}

import org.scalatest.freespec.FixtureAsyncFreeSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.testing.scalatest.AsyncIOSpec
import cats.syntax.all.*

// Схема V1 і механіка append-only (ADR-0015, ADR-0023) на свіжому Postgres:
// init.sh → Flyway під zoshyt_migrate → перевірки під кожною роллю. Дані — вигадані.
final class JournalSchemaSpec extends FixtureAsyncFreeSpec with AsyncIOSpec with JournalPostgresFixture with Matchers:
  import JournalSchemaSpec.*

  private val PermissionDenied = "42501"
  private val UniqueViolation  = "23505"
  private val FkViolation      = "23503"
  private val RaiseException   = "P0001"

  // Свіжа школа + викладач на тест: тести ділять одну БД і не залежать від порядку.
  private def seed(xa: Transactor[IO]): IO[Seed] =
    val seed = Seed(UUID.randomUUID(), UUID.randomUUID())
    (sql"insert into schools (id, name) values (${seed.school}, 'Студія «Тест»')".update.run *>
      sql"insert into teachers (id, display_name) values (${seed.teacher}, 'Вигадана Викладачка')".update.run)
      .transact(xa)
      .as(seed)

  private def insertEvent(school: UUID, seq: Int, actor: Option[UUID]): ConnectionIO[Int] =
    sql"""insert into events (school_id, seq, event_type, event_version, payload, actor_teacher_id, occurred_at)
          values ($school, $seq, 'TestEvent', 1, '{}'::jsonb, $actor, now())""".update.run

  private def run(xa: Transactor[IO])(cio: ConnectionIO[Int]): IO[Int] = cio.transact(xa)

  // Очікувана помилка БД → "SQLSTATE повідомлення"; успіх — провал тесту.
  private def failure(io: IO[Int]): IO[String] =
    io.attempt
      .flatMap:
        case Left(e: SQLException) => IO.pure(s"${Option(e.getSQLState).getOrElse("")} ${Option(e.getMessage).getOrElse("")}")
        case Left(e)               => IO.raiseError[String](e)
        case Right(rows)           => IO.raiseError[String](AssertionError(s"expected an SQL error, got $rows row(s)"))

  "Flyway applies exactly one journal migration (V1)" in: db =>
    IO.pure(db.applied).asserting(_ shouldBe 1)

  "(а) app inserts events with and without actor" in: db =>
    seed(db.app)
      .flatMap(s => (run(db.app)(insertEvent(s.school, 1, Option(s.teacher))), run(db.app)(insertEvent(s.school, 2, None))).mapN(_ + _))
      .asserting(_ shouldBe 2)

  "(б) app cannot update events" in: db =>
    failure(seed(db.app).flatMap(s => run(db.app)(sql"update events set event_type = 'X' where school_id = ${s.school}".update.run)))
      .asserting(_ should startWith(PermissionDenied))

  "(б) app cannot delete events" in: db =>
    failure(seed(db.app).flatMap(s => run(db.app)(sql"delete from events where school_id = ${s.school}".update.run)))
      .asserting(_ should startWith(PermissionDenied))

  "(в) duplicate (school_id, seq) is a unique violation" in: db =>
    failure(seed(db.app).flatMap(s => run(db.app)(insertEvent(s.school, 1, None) *> insertEvent(s.school, 1, None))))
      .asserting(_ should (startWith(UniqueViolation) and include("events_school_id_seq_key")))

  "(г) second owner of a school violates one_owner_per_school" in: db =>
    val second = UUID.randomUUID()
    failure(
      seed(db.app).flatMap: s =>
        run(db.app):
          sql"insert into teachers (id, display_name) values ($second, 'Друга Вигадана')".update.run *>
            sql"insert into school_members (school_id, teacher_id, role) values (${s.school}, ${s.teacher}, 'owner')".update.run *>
            sql"insert into school_members (school_id, teacher_id, role) values (${s.school}, $second, 'owner')".update.run
    ).asserting(_ should (startWith(UniqueViolation) and include("one_owner_per_school")))

  "(д) event for a non-existent school is an FK violation" in: db =>
    failure(run(db.app)(insertEvent(UUID.randomUUID(), 1, None)))
      .asserting(_ should (startWith(FkViolation) and include("events_school_id_fkey")))

  "(е) readonly can select" in: db =>
    sql"select count(*) from events".query[Long].unique.transact(db.readonly).asserting(_ should be >= 0L)

  "(є) readonly cannot insert into events" in: db =>
    failure(seed(db.app).flatMap(s => run(db.readonly)(insertEvent(s.school, 1, None))))
      .asserting(_ should startWith(PermissionDenied))

  "(ж) readonly cannot insert into schools" in: db =>
    failure(run(db.readonly)(sql"insert into schools (id, name) values (${UUID.randomUUID()}, 'Ні')".update.run))
      .asserting(_ should startWith(PermissionDenied))

  "(з) migrate cannot update events: trigger" in: db =>
    failure(
      seed(db.app).flatMap(s => run(db.app)(insertEvent(s.school, 1, None)) *> run(db.migrate)(sql"update events set event_type = 'X' where school_id = ${s.school}".update.run))
    ).asserting(_ should (startWith(RaiseException) and include("events is append-only")))

  "(з) migrate cannot delete events: trigger" in: db =>
    failure(
      seed(db.app).flatMap(s => run(db.app)(insertEvent(s.school, 1, None)) *> run(db.migrate)(sql"delete from events where school_id = ${s.school}".update.run))
    ).asserting(_ should (startWith(RaiseException) and include("events is append-only")))

  "(и) app cannot insert into flyway_schema_history" in: db =>
    failure(
      run(db.app)(sql"insert into flyway_schema_history (installed_rank, description, type, script, installed_by, execution_time, success) values (999, 'x', 'SQL', 'x', 'x', 0, true)".update.run)
    )
      .asserting(_ should startWith(PermissionDenied))

  "(и) app cannot update flyway_schema_history" in: db =>
    failure(run(db.app)(sql"update flyway_schema_history set success = false".update.run))
      .asserting(_ should startWith(PermissionDenied))

  "(и) app cannot delete from flyway_schema_history" in: db =>
    failure(run(db.app)(sql"delete from flyway_schema_history".update.run))
      .asserting(_ should startWith(PermissionDenied))

object JournalSchemaSpec:
  final case class Seed(school: UUID, teacher: UUID)
