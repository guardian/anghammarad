package com.gu.anghammarad

import com.gu.anghammarad.models._
import com.typesafe.scalalogging.StrictLogging
import org.json.{JSONArray, JSONObject}

object Json extends StrictLogging {
  private[anghammarad] def messageJson(
      message: String,
      sourceSystem: String,
      channel: RequestedChannel,
      targets: List[Target],
      actions: List[Action],
      threadKey: Option[String]
  ): String = {
    val channelStr = channel match {
      case Email                   => "email"
      case HangoutsChat            => "hangouts"
      case All                     => "all"
      case Preferred(Email)        => "prefer email"
      case Preferred(HangoutsChat) => "prefer hangouts"
    }
    val json = new JSONObject()
      .put("message", nullToEmpty(message))
      .put("sender", nullToEmpty(sourceSystem))
      .put("channel", channelStr)
      .put("target", targetJson(targets))
      .put("actions", actionsJson(actions))
    threadKey.foreach(json.put("threadKey", _))
    json.toString
  }

  private def targetJson(targets: List[Target]): JSONObject =
    targets.foldLeft(new JSONObject()) { (json, target) =>
      val (key, value) = target match {
        case Stack(stack)                   => "Stack" -> stack
        case Stage(stage)                   => "Stage" -> stage
        case App(app)                       => "App" -> app
        case AwsAccount(awsAccount)         => "AwsAccount" -> awsAccount
        case GithubTeamSlug(githubTeamSlug) =>
          "GithubTeamSlug" -> githubTeamSlug
      }
      json.put(key, nullToEmpty(value))
    }

  private def actionsJson(actions: List[Action]): JSONArray =
    actions.foldLeft(new JSONArray()) { (json, action) =>
      json.put(
        new JSONObject()
          .put("cta", nullToEmpty(action.cta))
          .put("url", nullToEmpty(action.url))
      )
    }

  /** JSONObject leaves out fields that are null, but Anghammarad rejects
    * messages with missing fields.
    */
  private def nullToEmpty(text: String): String =
    Option(text).getOrElse("")
}
