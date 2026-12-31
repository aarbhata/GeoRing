const RECIPIENT_EMAIL = "prajwalrbhat13@gmail.com";
const SENDER_NAME = "GeoRing Feedback";
const TIMEZONE = "Asia/Kolkata";
const MAX_WORDS = 300;

function doPost(e) {
  try {
    const raw = (e && e.postData && e.postData.contents) ? e.postData.contents : "{}";
    const data = JSON.parse(raw);

    // Silent honeypot spam protection
    if (data.website && String(data.website).trim() !== "") {
      return jsonResponse({ ok: true });
    }

    const topic = String(data.topic || "General Feedback").trim().slice(0, 80) || "General Feedback";
    const name = String(data.name || "Anonymous").trim().slice(0, 100) || "Anonymous";
    const replyEmail = String(data.email || "").trim().slice(0, 120);
    const message = String(data.message || "").trim();

    if (!message) {
      return jsonResponse({ ok: false, error: "Message is required." });
    }

    const wordCount = message.split(/\s+/).filter(Boolean).length;
    if (wordCount > MAX_WORDS) {
      return jsonResponse({ ok: false, error: "Message exceeds 300-word limit." });
    }

    const now = new Date();
    const ticketId = getNextTicketId(now);
    const formattedDate = Utilities.formatDate(now, TIMEZONE, "dd MMM yyyy, hh:mm a 'IST'");
    const hasValidEmail = Boolean(replyEmail && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(replyEmail));
    const badge = getTopicStyle(topic);

    const subject = `GeoRing Feedback (Ticket ID: ${ticketId}) — ${topic}`;

    const plainBody = [
      "GEORING — USER FEEDBACK",
      `Ticket ID: ${ticketId}`,
      `Received: ${formattedDate}`,
      `Category: ${topic}`,
      `Submitted By: ${name}`,
      `Reply-To: ${hasValidEmail ? replyEmail : "Not provided"}`,
      `Word Count: ${wordCount} / ${MAX_WORDS}`,
      "",
      "MESSAGE:",
      message
    ].join("\n");

    const htmlBody = buildOfficialHtmlEmail({
      ticketId,
      formattedDate,
      topic,
      badge,
      name,
      replyEmail,
      hasValidEmail,
      wordCount,
      message
    });

    const mailOptions = {
      to: RECIPIENT_EMAIL,
      name: SENDER_NAME,
      subject: subject,
      body: plainBody,
      htmlBody: htmlBody
    };

    if (hasValidEmail) {
      mailOptions.replyTo = replyEmail;
    }

    MailApp.sendEmail(mailOptions);
    return jsonResponse({ ok: true, ticketId: ticketId });
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  }
}

function getNextTicketId(date) {
  const lock = LockService.getScriptLock();
  lock.waitLock(5000);
  try {
    const today = Utilities.formatDate(date, TIMEZONE, "ddMMyyyy");
    const props = PropertiesService.getScriptProperties();
    const lastDate = props.getProperty("LAST_TICKET_DATE") || "";
    const lastCount = parseInt(props.getProperty("LAST_TICKET_COUNT") || "0", 10);
    const nextCount = (lastDate === today && !isNaN(lastCount)) ? lastCount + 1 : 1;

    props.setProperties({
      LAST_TICKET_DATE: today,
      LAST_TICKET_COUNT: String(nextCount)
    });
    return `GR-${today}-${nextCount}`;
  } finally {
    lock.releaseLock();
  }
}

function getTopicStyle(topic) {
  const lower = topic.toLowerCase();
  if (lower.includes("bug") || lower.includes("issue") || lower.includes("crash")) {
    return { bg: "#FEE2E2", text: "#B91C1C", border: "#FECACA", accent: "#DC2626" };
  }
  if (lower.includes("feature") || lower.includes("idea") || lower.includes("request")) {
    return { bg: "#E0E7FF", text: "#3730A3", border: "#C7D2FE", accent: "#4F46E5" };
  }
  if (lower.includes("ui") || lower.includes("design") || lower.includes("ux")) {
    return { bg: "#F3E8FF", text: "#6B21A8", border: "#E9D5FF", accent: "#9333EA" };
  }
  if (lower.includes("location") || lower.includes("gps") || lower.includes("accuracy")) {
    return { bg: "#FEF3C7", text: "#92400E", border: "#FDE68A", accent: "#D97706" };
  }
  return { bg: "#DCFCE7", text: "#166534", border: "#BBF7D0", accent: "#16A34A" };
}

function escapeHtml(str) {
  return String(str)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function buildOfficialHtmlEmail(p) {
  const safeName = escapeHtml(p.name);
  const safeTopic = escapeHtml(p.topic);
  const safeTicket = escapeHtml(p.ticketId);
  const safeDate = escapeHtml(p.formattedDate);
  const safeEmail = escapeHtml(p.replyEmail);
  const safeMessageHtml = escapeHtml(p.message).replace(/\r?\n/g, "<br>");
  const mailtoSubject = encodeURIComponent(`Re: GeoRing Feedback (Ticket ID: ${p.ticketId})`);

  const replyEmailCell = p.hasValidEmail
    ? `<a href="mailto:${safeEmail}" style="color:#111827;text-decoration:underline;font-weight:500;">${safeEmail}</a>`
    : `<span style="color:#9CA3AF;font-style:italic;">Not provided</span>`;

  const replyButtonRow = p.hasValidEmail
    ? `
      <tr>
        <td style="padding:20px 32px 0 32px;">
          <table role="presentation" cellspacing="0" cellpadding="0" border="0">
            <tr>
              <td align="center" style="border-radius:8px;background-color:#111827;">
                <a href="mailto:${safeEmail}?subject=${mailtoSubject}"
                   style="display:inline-block;padding:11px 22px;font-size:13px;font-weight:600;color:#FFFFFF;text-decoration:none;border-radius:8px;">
                  Reply to ${safeName}
                </a>
              </td>
            </tr>
          </table>
        </td>
      </tr>`
    : "";

  return `
<div style="margin:0;padding:28px 14px;background-color:#F3F4F6;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#111827;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0">
    <tr>
      <td align="center">
        <table role="presentation" width="580" cellspacing="0" cellpadding="0" border="0"
               style="max-width:580px;width:100%;background-color:#FFFFFF;border-radius:14px;overflow:hidden;border:1px solid #E5E7EB;">

          <tr>
            <td style="background-color:#0D0F14;padding:24px 32px;border-bottom:3px solid ${p.badge.accent};">
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0">
                <tr>
                  <td align="left" valign="middle">
                    <div style="font-size:22px;font-weight:800;letter-spacing:-0.4px;line-height:1.1;">
                      <span style="color:#FFFFFF;">Geo</span><span style="color:${p.badge.accent};">Ring</span>
                    </div>
                    <div style="font-size:11px;font-weight:600;letter-spacing:1.3px;color:#9CA3AF;text-transform:uppercase;margin-top:4px;">
                      User Feedback
                    </div>
                  </td>
                  <td align="right" valign="middle">
                    <div style="display:inline-block;background-color:#1A1E28;border:1px solid #2D3342;padding:6px 12px;border-radius:8px;text-align:right;">
                      <div style="font-size:9px;font-weight:700;letter-spacing:1px;color:#9CA3AF;text-transform:uppercase;line-height:1.2;">
                        Ticket ID
                      </div>
                      <div style="color:#FFFFFF;font-family:Consolas,Menlo,monospace;font-size:13px;font-weight:700;line-height:1.3;margin-top:1px;">
                        ${safeTicket}
                      </div>
                    </div>
                  </td>
                </tr>
              </table>
            </td>
          </tr>

          <tr>
            <td style="padding:22px 32px 14px 32px;">
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0">
                <tr>
                  <td align="left" valign="middle">
                    <span style="display:inline-block;background-color:${p.badge.bg};color:${p.badge.text};border:1px solid ${p.badge.border};font-size:12px;font-weight:700;padding:5px 12px;border-radius:999px;">
                      ${safeTopic}
                    </span>
                  </td>
                  <td align="right" valign="middle" style="font-size:12px;color:#6B7280;font-weight:500;">
                    ${safeDate}
                  </td>
                </tr>
              </table>
            </td>
          </tr>

          <tr>
            <td style="padding:4px 32px 20px 32px;">
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0"
                     style="background-color:#F9FAFB;border:1px solid #E5E7EB;border-radius:10px;">
                <tr>
                  <td style="padding:12px 16px;font-size:11px;font-weight:700;color:#6B7280;text-transform:uppercase;letter-spacing:0.6px;width:125px;border-bottom:1px solid #ECEEF2;">
                    Ticket ID
                  </td>
                  <td style="padding:12px 16px;font-size:13px;font-weight:700;color:#111827;font-family:Consolas,Menlo,monospace;border-bottom:1px solid #ECEEF2;">
                    ${safeTicket}
                  </td>
                </tr>
                <tr>
                  <td style="padding:12px 16px;font-size:11px;font-weight:700;color:#6B7280;text-transform:uppercase;letter-spacing:0.6px;border-bottom:1px solid #ECEEF2;">
                    Submitted By
                  </td>
                  <td style="padding:12px 16px;font-size:14px;font-weight:600;color:#111827;border-bottom:1px solid #ECEEF2;">
                    ${safeName}
                  </td>
                </tr>
                <tr>
                  <td style="padding:12px 16px;font-size:11px;font-weight:700;color:#6B7280;text-transform:uppercase;letter-spacing:0.6px;border-bottom:1px solid #ECEEF2;">
                    Reply-To
                  </td>
                  <td style="padding:12px 16px;font-size:14px;color:#111827;border-bottom:1px solid #ECEEF2;">
                    ${replyEmailCell}
                  </td>
                </tr>
                <tr>
                  <td style="padding:12px 16px;font-size:11px;font-weight:700;color:#6B7280;text-transform:uppercase;letter-spacing:0.6px;">
                    Word Count
                  </td>
                  <td style="padding:12px 16px;font-size:13px;color:#374151;font-family:Consolas,Menlo,monospace;">
                    ${p.wordCount} / ${MAX_WORDS} words
                  </td>
                </tr>
              </table>
            </td>
          </tr>

          <tr>
            <td style="padding:0 32px;">
              <div style="font-size:11px;font-weight:700;letter-spacing:1.1px;color:#6B7280;text-transform:uppercase;margin-bottom:10px;">
                Message
              </div>
              <div style="background-color:#FFFFFF;border:1px solid #E5E7EB;border-left:4px solid ${p.badge.accent};border-radius:8px;padding:18px 20px;font-size:15px;line-height:1.65;color:#1F2937;">
                ${safeMessageHtml}
              </div>
            </td>
          </tr>
          ${replyButtonRow}

          <tr>
            <td style="padding:26px 32px 24px 32px;">
              <div style="border-top:1px solid #E5E7EB;padding-top:16px;font-size:12px;color:#9CA3AF;line-height:1.5;">
                Sent automatically via <strong style="color:#4B5563;">GeoRing</strong> In-App Feedback.
                Hit Reply directly in Gmail to respond.
              </div>
            </td>
          </tr>

        </table>
      </td>
    </tr>
  </table>
</div>`.trim();
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
