package com.gu.anghammarad.messages

import com.gu.anghammarad.common.AnghammaradException.Fail
import com.gu.anghammarad.models.HangoutMessage
import sttp.client3.{
  HttpURLConnectionBackend,
  Response,
  UriContext,
  basicRequest
}
import sttp.model.Uri

import scala.util.{Success, Try}

object HangoutsService {

  def webhookEndpoint(webhook: String, message: HangoutMessage): Uri =
    if (message.threadKey.nonEmpty)
      uri"$webhook&messageReplyOption=REPLY_MESSAGE_FALLBACK_TO_NEW_THREAD"
    else
      uri"$webhook"

  def postMessage(
      webhook: String,
      message: HangoutMessage
  ): Response[Either[String, String]] = {
    val endpoint = webhookEndpoint(webhook, message)

    val backend = HttpURLConnectionBackend()
    basicRequest
      .body(message.cardJson)
      .post(endpoint)
      .send(backend)
  }

  def checkResponse(response: Response[Either[String, String]]): Try[Unit] = {
    if (response.isSuccess)
      Success(())
    else
      Fail(
        s"Unable to send message. Received response code of: ${response.statusText}."
      )
  }

  def sendHangoutsMessage(
      webhook: String,
      message: HangoutMessage
  ): Try[Unit] = {
    for {
      response <- Try { postMessage(webhook, message) }
      successOrFailure <- checkResponse(response)
    } yield successOrFailure
  }
}
