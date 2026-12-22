package com.gu.anghammarad

import com.gu.anghammarad.messages.Messages._
import com.gu.anghammarad.messages.{HangoutsService, Messages}
import com.gu.anghammarad.models._
import io.circe.Json
import io.circe.parser._
import org.scalatest.EitherValues
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers

import scala.io.Source
import scala.util.Using
import scala.util.{Failure, Success}

class MessagesTest extends AnyFreeSpec with Matchers with EitherValues {
  "emailMessage" - {
    "plain text" - {
      "sets the subject" in {
        val notification = testNotification("subject", "message")
        emailMessage(notification).subject shouldEqual "subject"
      }

      "if actions are present" - {
        val notification = testNotification(
          "subject",
          "message",
          Action("cta1", "url1"),
          Action("cta2", "url2")
        )

        "adds divider" in {
          emailMessage(notification).plainText should include("_____________")
        }

        "adds actions after divider" in {
          val chunks =
            emailMessage(notification).plainText.split("_____________")
          chunks(1) should (include("cta1") and include("url1") and include(
            "cta2"
          ) and include("url2"))
        }

        "includes the message" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).plainText should include("message")
        }

        "includes the Anghammarad notice with source system" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).plainText should (include(
            notification.sourceSystem
          ) and include("Anghammarad"))
        }
      }

      "if actions are not present" - {
        val notification = testNotification("subject", "message")

        "does not add divider" in {
          emailMessage(
            notification
          ).plainText should not include "_____________"
        }

        "uses the given message" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).plainText should startWith("message")
        }

        "includes the Anghammarad notice with source system" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).plainText should (include(
            notification.sourceSystem
          ) and include("Anghammarad"))
        }
      }
    }

    "html" - {
      "for all messages" - {
        val notification =
          testNotification("subject", "message line 1\nmessage line 2")

        "replaces newlines with <br> tags" in {
          emailMessage(notification).html should include(
            "message line 1<br>message line 2"
          )
        }
      }

      "if actions are present" - {
        val notification = testNotification(
          "subject",
          "message",
          Action("cta1", "url1"),
          Action("cta2", "url2")
        )

        "adds divider" in {
          emailMessage(notification).html should include("<hr")
        }

        "adds actions after divider" in {
          val chunks = emailMessage(notification).html.split("<hr")
          chunks(1) should (include("""<a href="url1">cta1</a>""") and include(
            """<a href="url2">cta2</a>"""
          ))
        }

        "includes the given message if it is simple" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).html should include("message")
        }

        "includes the Anghammarad notice with source system" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).html should (include(
            notification.sourceSystem
          ) and include("Anghammarad"))
        }
      }

      "if actions are not present" - {
        val notification = testNotification("subject", "message")

        "does not add divider" in {
          emailMessage(notification).html should not include "<hr"
        }

        "includes the given message if it is simple" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).html should include("message")
        }

        "converts markdown to HTML" in {
          val notification = testNotification("subject", "*em* **strong**")
          emailMessage(notification).html should (include(
            "<em>em</em>"
          ) and include("<strong>strong</strong>"))
        }

        "includes the Anghammarad notice with source system" in {
          val notification = testNotification("subject", "message")
          emailMessage(notification).html should (include(
            notification.sourceSystem
          ) and include("Anghammarad"))
        }
      }
    }
  }

  "hangoutMessage" - {
    "if actions are present" - {
      val notification = testNotification(
        "subject",
        "message",
        Action("cta1", "url1"),
        Action("cta2", "url2")
      )

      "is valid JSON" in {
        val message = hangoutMessage(notification)
        val result = parse(message.cardJson)
        result match {
          case Right(_)  =>
          case Left(err) => throw err
        }
      }

      "includes buttons for actions" in {
        val message = hangoutMessage(notification)
        val json = parse(message.cardJson).value
        json.\\("textButton") should have length 2
      }

      "sets header as subject" in {
        val message = hangoutMessage(notification)
        message.cardJson should include(s""""header": "subject"""")
      }

      "includes the Anghammarad notice with source system" in {
        val message = hangoutMessage(notification)
        message.cardJson should (include(notification.sourceSystem) and include(
          "Anghammarad"
        ))
      }
    }

    "if no actions are present" - {
      val notification = testNotification("subject", "message")

      "is valid JSON" in {
        val message = hangoutMessage(notification)
        val result = parse(message.cardJson)
        result match {
          case Right(_)  =>
          case Left(err) => throw err
        }
      }

      "does not include buttons widgets at all" in {
        val message = hangoutMessage(notification)
        val json = parse(message.cardJson).value
        json.\\("buttons") shouldBe empty
      }

      "includes the Anghammarad notice with source system" in {
        val message = hangoutMessage(notification)
        message.cardJson should (include(notification.sourceSystem) and include(
          "Anghammarad"
        ))
      }
    }

    "if a thread key is present" - {
      val notification =
        testNotification("subject", "message").copy(threadKey =
          Some("my-thread")
        )

      "passes the thread key on in the message" in {
        hangoutMessage(notification).threadKey shouldEqual Some("my-thread")
      }
    }

    "card JSON structure" - {
      "with a thread key" in {
        val notification =
          testNotification("subject", "message").copy(threadKey =
            Some("my-thread")
          )
        parse(hangoutMessage(notification).cardJson).value shouldEqual
          loadJson("/hangouts/with-thread-key.json")
      }

      "with actions" in {
        val notification = testNotification(
          "subject",
          "message",
          Action("cta1", "url1"),
          Action("cta2", "url2")
        )
        parse(hangoutMessage(notification).cardJson).value shouldEqual
          loadJson("/hangouts/with-actions.json")
      }

      "without actions" in {
        val notification = testNotification("subject", "message")
        parse(hangoutMessage(notification).cardJson).value shouldEqual
          loadJson("/hangouts/without-actions.json")
      }

      "escapes special characters in the subject, message and actions" in {
        val notification = testNotification(
          "Sub \"ject\"",
          "Hello **bold** & <b>",
          Action("Say \"hi\"", "https://example.com/?a=1&b=\"2\""),
          Action("Two", "https://example.com/2")
        )
        parse(hangoutMessage(notification).cardJson).value shouldEqual
          loadJson("/hangouts/escaping.json")
      }
    }
  }

  "HangoutsService.webhookEndpoint" - {
    val webhook =
      "https://chat.googleapis.com/v1/spaces/S/messages?key=k&token=t"

    "adds the reply fallback option if a thread key is present" in {
      val endpoint = HangoutsService.webhookEndpoint(
        webhook,
        HangoutMessage("{}", Some("my-thread"))
      )
      endpoint.toString shouldEqual
        s"$webhook&messageReplyOption=REPLY_MESSAGE_FALLBACK_TO_NEW_THREAD"
    }

    "leaves the webhook unchanged if no thread key is present" in {
      val endpoint =
        HangoutsService.webhookEndpoint(webhook, HangoutMessage("{}", None))
      endpoint.toString shouldEqual webhook
    }
  }

  private def loadJson(resource: String): Json = {
    Using.resource(Source.fromURL(getClass.getResource(resource))) { source =>
      parse(source.mkString).value
    }
  }

  def testNotification(
      subject: String,
      message: String,
      actions: Action*
  ): Notification = {
    Notification(subject, message, actions.toList, Nil, All, "test", None)
  }

  /** This is useful for iterating on the card format.
    *
    * Switch ignore to in and run this test to send test message
    *
    * TODO: you will need to provide a webhook and we should make this test read
    * that out of config outside this repo for safety
    */
  "test end-to-end hangouts message" ignore {
    val notification = Notification(
      "Subject",
      "Mentions don't work in card messages yet.\nMessage *with* some **styles**!",
      List(
        Action("CTA", "https://example.com/"),
        Action("Another CTA", "https://example.com/")
      ),
      Nil,
      HangoutsChat,
      "Testing",
      None
    )
    val message = Messages.hangoutMessage(notification)
    // println(message.cardJson)
    val result = HangoutsService.sendHangoutsMessage("???", message)
    result match {
      case Success(_)   => ()
      case Failure(err) => throw err
    }
  }
}
