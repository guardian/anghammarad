package com.gu.anghammarad.messages

import com.gu.anghammarad.models._
import com.vladsch.flexmark.ext.gfm.strikethrough.StrikethroughExtension
import com.vladsch.flexmark.ext.tables.TablesExtension
import com.vladsch.flexmark.html.HtmlRenderer
import com.vladsch.flexmark.parser.Parser
import com.vladsch.flexmark.util.data.MutableDataSet
import com.vladsch.flexmark.util.misc.Extension
import io.circe.{Json, Printer}

import scala.jdk.CollectionConverters._

object Messages {
  private val mdExtensions: List[Extension] = List(
    TablesExtension.create(),
    StrikethroughExtension.create()
  )

  private[anghammarad] val mdOptions = new MutableDataSet()
    .set(Parser.EXTENSIONS, mdExtensions.asJava)

  private[anghammarad] val mdParser = Parser.builder(mdOptions).build
  private[anghammarad] val mdRenderer = HtmlRenderer.builder(mdOptions).build()

  def createMessages(
      notification: Notification,
      addressees: List[(Channel, Contact)]
  ): List[(Message, Contact)] = {
    addressees.map {
      case (Email, contact) =>
        emailMessage(notification) -> contact
      case (HangoutsChat, contact) =>
        hangoutMessage(notification) -> contact
    }
  }

  def fallbackNotification(
      notification: Notification,
      err: Throwable
  ): Notification = notification.copy(
    target = List(App("anghammarad")),
    channel = Preferred(HangoutsChat),
    subject = "Anghammarad failed to deliver a notification",
    message = failureMessage(notification, err)
  )

  private def failureMessage(
      originalNotification: Notification,
      err: Throwable
  ): String = {
    s"""
       |Anghammarad's [config](https://github.com/guardian/anghammarad-config) is missing or incomplete for the following targets:
       |${originalNotification.target.mkString("\n")}.
       |
       |**Error**:
       |${err.getMessage}
       |
       |**Requested channel**:
       |${originalNotification.channel}
       |
       |**Subject**:
       |${originalNotification.subject}
       |
       |**Body**:
       |${originalNotification.message}
       |""".stripMargin
  }

  def emailMessage(notification: Notification): EmailMessage = {
    val (markdown, plaintext) =
      if (notification.actions.isEmpty) {
        (notification.message, notification.message)
      } else {
        val actionPrefix =
          s"""
             |_____________________
             |
             |""".stripMargin

        val htmlActions = notification.actions
          .map { action =>
            s"[${action.cta}](${action.url})"
          }
          .mkString("\n\n")
        val plainTextActions = notification.actions
          .map { action =>
            s"${action.cta} - ${action.url}"
          }
          .mkString("\n\n")

        (
          notification.message + actionPrefix + htmlActions,
          notification.message + actionPrefix + plainTextActions
        )
      }

    val markdownWithNotice = markdown + anghammaradNotice(notification)
    val plaintextWithNotice = plaintext + anghammaradNotice(notification)

    val html = mdRenderer
      .render(mdParser.parse(markdownWithNotice))
      .replace("\n", "<br>")

    EmailMessage(
      notification.subject,
      plaintextWithNotice,
      html
    )
  }

  def hangoutMessage(notification: Notification): HangoutMessage = {
    val messageWithAnghammaradNotice =
      notification.message ++ anghammaradNotice(notification)

    val messageContent = mdRenderer
      .render(mdParser.parse(messageWithAnghammaradNotice))
      // hangouts chat supports a subset of tags that differs from the flexmark-generated HTML
      .replace("<strong>", "<b>")
      .replace("</strong>", "</b>")
      .replace("<em>", "<i>")
      .replace("</em>", "</i>")
      .replace("<p>", "")
      .replace("</p>", "<br>")

    // Our messages are a text section and optional CTAs.
    val sections =
      Json.obj(
        "header" -> Json.fromString(notification.subject),
        "widgets" -> Json.arr(
          Json.obj(
            "textParagraph" -> Json.obj(
              "text" -> Json.fromString(messageContent)
            )
          )
        )
      ) :: buttonSection(notification.actions).toList

    val cards =
      "cards" -> Json.arr(Json.obj("sections" -> Json.fromValues(sections)))
    val thread = notification.threadKey.map { threadKey =>
      "thread" -> Json.obj("threadKey" -> Json.fromString(threadKey))
    }

    val json =
      Json
        // build our JSON object from the "cards" data and the optional thread-key
        .fromFields(cards :: thread.toList)
        .printWith(Printer.spaces2.copy(colonLeft = ""))

    HangoutMessage(json, notification.threadKey)
  }

  private def buttonSection(actions: List[Action]): Option[Json] = {
    if (actions.isEmpty) {
      None
    } else {
      Some(
        Json.obj(
          "widgets" -> Json.arr(
            Json.obj("buttons" -> Json.fromValues(actions.map(textButton)))
          )
        )
      )
    }
  }

  private def textButton(action: Action): Json = {
    Json.obj(
      "textButton" -> Json.obj(
        "text" -> Json.fromString(action.cta),
        "onClick" -> Json.obj(
          "openLink" -> Json.obj("url" -> Json.fromString(action.url))
        )
      )
    )
  }

  private def anghammaradNotice(notification: Notification): String = {
    s"""
       |
       |This message was sent by ${notification.sourceSystem} via [Anghammarad](https://github.com/guardian/anghammarad).
       |""".stripMargin
  }
}
