package com.gu.anghammarad

import cats.syntax.traverse._
import com.gu.anghammarad.Json.messageJson
import com.gu.anghammarad.models._
import io.circe.parser.parse
import io.circe.{Json => CirceJson}
import org.scalacheck.Arbitrary.arbitrary
import org.scalacheck.Gen
import org.scalacheck.cats.implicits._
import org.scalatest.EitherValues
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks

class JsonTest
    extends AnyFreeSpec
    with Matchers
    with EitherValues
    with ScalaCheckPropertyChecks {

  private val channelNames = List[(RequestedChannel, String)](
    Email -> "email",
    HangoutsChat -> "hangouts",
    All -> "all",
    Preferred(Email) -> "prefer email",
    Preferred(HangoutsChat) -> "prefer hangouts"
  )

  private val targetTypes = List[(String, String => Target)](
    "Stack" -> (Stack(_)),
    "Stage" -> (Stage(_)),
    "App" -> (App(_)),
    "AwsAccount" -> (AwsAccount(_)),
    "GithubTeamSlug" -> (GithubTeamSlug(_))
  )

  private case class TargetField(key: String, value: String, target: Target)

  /** At most one target of each type, with its expected JSON field. */
  private val genTargetFields: Gen[List[TargetField]] =
    for {
      types <- Gen.someOf(targetTypes)
      fields <- types.toList.traverse { case (key, builder) =>
        arbitrary[String].map(str => TargetField(key, str, builder(str)))
      }
    } yield fields

  "messageJson" - {
    "produces the expected JSON structure" in {
      val result = messageJson(
        "message",
        "source",
        HangoutsChat,
        List(
          Stack("stack"),
          Stage("stage"),
          App("app"),
          AwsAccount("123456789"),
          GithubTeamSlug("my-team")
        ),
        List(
          Action("cta1", "https://example.com/1"),
          Action("cta2", "https://example.com/2")
        ),
        Some("my-thread")
      )
      parse(result).value.spaces2SortKeys shouldEqual parse("""{
        "message": "message",
        "sender": "source",
        "channel": "hangouts",
        "target": {
          "Stack": "stack",
          "Stage": "stage",
          "App": "app",
          "AwsAccount": "123456789",
          "GithubTeamSlug": "my-team"
        },
        "actions": [
          { "cta": "cta1", "url": "https://example.com/1" },
          { "cta": "cta2", "url": "https://example.com/2" }
        ],
        "threadKey": "my-thread"
      }""").value.spaces2SortKeys
    }

    "leaves out the thread key field if there is no thread key" in {
      val json = parse(messageJson("message", "source", All, Nil, Nil, None))
      json.value.hcursor.downField("threadKey").succeeded shouldEqual false
    }

    channelNames.foreach { case (channel, name) =>
      s"represents the $channel channel as '$name'" in {
        val json =
          parse(messageJson("message", "source", channel, Nil, Nil, None))
        json.value.hcursor.get[String]("channel").value shouldEqual name
      }
    }

    "passes through any text unchanged" in {
      forAll(
        (arbitrary[String], "message"),
        (arbitrary[String], "source"),
        (genTargetFields, "targetFields"),
        (arbitrary[List[(String, String)]], "actionFields"),
        (arbitrary[String], "threadKey")
      ) { (message, source, targetFields, actionFields, threadKey) =>
        val targets = targetFields.map(_.target)
        val actions = actionFields.map { case (cta, url) => Action(cta, url) }

        val result =
          messageJson(message, source, All, targets, actions, Some(threadKey))

        val expected = CirceJson.obj(
          "message" -> CirceJson.fromString(message),
          "sender" -> CirceJson.fromString(source),
          "channel" -> CirceJson.fromString("all"),
          "target" -> CirceJson.fromFields(targetFields.map { field =>
            field.key -> CirceJson.fromString(field.value)
          }),
          "actions" -> CirceJson.fromValues(actionFields.map {
            case (cta, url) =>
              CirceJson.obj(
                "cta" -> CirceJson.fromString(cta),
                "url" -> CirceJson.fromString(url)
              )
          }),
          "threadKey" -> CirceJson.fromString(threadKey)
        )
        parse(result).value.spaces2SortKeys shouldEqual expected.spaces2SortKeys
      }
    }

    "uses the last target if there is more than one of the same type" in {
      val targets = List(Stack("first"), Stack("last"))
      val json =
        parse(messageJson("message", "source", All, targets, Nil, None))
      json.value.hcursor
        .downField("target")
        .get[String]("Stack")
        .value shouldEqual "last"
    }

    // Callers often use Throwable.getMessage as the message, which can be null
    "represents null text as an empty string" in {
      val result = messageJson(
        null,
        null,
        All,
        List(Stack(null)),
        List(Action(null, null)),
        None
      )
      parse(result).value.spaces2SortKeys shouldEqual parse("""{
        "message": "",
        "sender": "",
        "channel": "all",
        "target": { "Stack": "" },
        "actions": [{ "cta": "", "url": "" }]
      }""").value.spaces2SortKeys
    }
  }
}
