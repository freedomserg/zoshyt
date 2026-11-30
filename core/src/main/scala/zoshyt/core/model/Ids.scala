package zoshyt.core.model

import java.util.UUID

// `school` у коді = «заклад» в UI (ADR-0017); таблицю й school_id не перейменовувати.
opaque type SchoolId = UUID
object SchoolId:
  def apply(value: UUID): SchoolId         = value
  extension (id: SchoolId) def value: UUID = id

  given CanEqual[SchoolId, SchoolId] = CanEqual.derived

// Назовні автентифікації — лише TeacherId (ADR-0022), не tg_user_id і не initData.
opaque type TeacherId = UUID
object TeacherId:
  def apply(value: UUID): TeacherId         = value
  extension (id: TeacherId) def value: UUID = id

  given CanEqual[TeacherId, TeacherId] = CanEqual.derived
