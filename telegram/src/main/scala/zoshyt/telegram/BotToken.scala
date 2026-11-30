package zoshyt.telegram

final class BotToken(val value: String):
  override def toString: String = "BotToken(***)"

  // Токен — у URI, тож і в текстах помилок http4s; їх — через redact.
  def redact(text: String): String = text.replace(value, "***")
