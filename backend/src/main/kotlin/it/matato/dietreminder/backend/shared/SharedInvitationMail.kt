package it.matato.dietreminder.backend.shared

import it.matato.dietreminder.backend.auth.NotificationTemplates
import it.matato.dietreminder.backend.google.googleHash
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener

// Clear invitation tokens exist only in this in-memory event and the recipient's message.
data class SharedInvitationMailRequested(val id: String, val email: String, val link: String?, val granted: Boolean)

@Component
class SharedInvitationMail(private val sender: ObjectProvider<JavaMailSender>, private val jdbc: JdbcTemplate,
    @Value("\${auth.mail-from:no-reply@dietreminder.local}") private val from: String) {
    @Async
    @TransactionalEventListener
    fun send(event: SharedInvitationMailRequested) {
        val delivery = try {
            val mail = sender.ifAvailable ?: error("Mail sender unavailable")
            val body = if (event.granted) "Ti è stato concesso accesso a una risorsa condivisa. Apri Diet Reminder. / Shared resource access granted. Open Diet Reminder."
                else "Accedi o registrati in Diet Reminder, verifica la tua email e accetta esplicitamente l’invito. / Sign in or register, verify your email and explicitly accept the invitation.\n\n${event.link}\n\nScade tra sette giorni. / Expires in seven days."
            NotificationTemplates.send(mail, from, event.email, "Diet Reminder - Invito / Invitation", body, "SHARED_INVITATION")
            "SENT"
        } catch (_: Exception) {
            org.slf4j.LoggerFactory.getLogger(javaClass).warn("Shared invitation delivery failed; explicit resend required")
            "FAILED"
        }
        jdbc.update("UPDATE resource_invitations SET delivery=? WHERE id=? AND delivery='QUEUED' AND token_hash IS NOT DISTINCT FROM ?", delivery, event.id, event.link?.substringAfter("#invitation=")?.let(::googleHash))
    }
}
