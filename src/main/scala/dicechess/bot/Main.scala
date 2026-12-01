package dicechess.bot

import com.sun.net.httpserver.HttpServer
import com.fortemate.dicechess.runtime.{CustomHandlerServer, TurnContext, WebhookHandler}

import scala.jdk.CollectionConverters.*

/** The Azure Functions custom-handler process. All webhook/HTTP-server plumbing — HMAC verification, the ownership
  * handshake, the JDK `HttpServer` itself — lives in `dicechess-bot-runtime` (`com.fortemate:dicechess-bot-runtime`);
  * this object only wires [[Strategy]] into it. That is the entire template: fork this repo, replace
  * `Strategy.chooseMoves`, deploy.
  *
  * Configuration (App Settings on Azure, plain env vars locally):
  *   - `DICECHESS_WEBHOOK_SECRET` — the per-bot signing key from webhook registration. Absent, only the registration
  *     handshake succeeds (deliberate: registration happens before the secret exists — deploy → register → set secret).
  *   - `PLAY_API_BASE_URL` — optional. Base URL used when resolving legal moves from the public, unauthenticated
  *     `GET /games/{id}/moves` endpoint when the inline tree is unavailable. Defaults to `https://api.fortemate.com`.
  */
object Main:

  val DefaultPlayApiBaseUrl = "https://api.fortemate.com"

  def main(args: Array[String]): Unit =
    val secret = sys.env.getOrElse("DICECHESS_WEBHOOK_SECRET", "")
    if secret.isEmpty then
      System.err.println("[bot] DICECHESS_WEBHOOK_SECRET is not set — only the verification handshake will succeed")
    val baseUrl = sys.env.getOrElse("PLAY_API_BASE_URL", DefaultPlayApiBaseUrl)

    val server = CustomHandlerServer.startFromEnvironment(webhookHandler(secret, baseUrl))
    println(s"[bot] random-move custom handler listening on :${server.getAddress.getPort}")
    Thread.currentThread().join() // serve until the host stops the process

  /** Start the server (exposed for the end-to-end test; port 0 = ephemeral). */
  def start(port: Int, secret: String, playApiBaseUrl: String = DefaultPlayApiBaseUrl): HttpServer =
    CustomHandlerServer.start(port, "/api/webhook", webhookHandler(secret, playApiBaseUrl))

  private def webhookHandler(secret: String, playApiBaseUrl: String): WebhookHandler =
    new WebhookHandler(secret, playApiBaseUrl, adaptStrategy).withLegalMovesFetch()

  /** Adapts `Strategy.chooseMoves` into `dicechess-bot-runtime`'s `BotStrategy` interface. */
  private def adaptStrategy: com.fortemate.dicechess.runtime.BotStrategy =
    (ctx: TurnContext) => new com.fortemate.dicechess.runtime.TurnAction(Strategy.chooseMoves(ctx).asJava)
