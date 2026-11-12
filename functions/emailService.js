/**
 * Multi-Provider Transactional Email Service
 * Integrates Resend API and Nodemailer SMTP (Gmail, SendGrid, Amazon SES)
 * Supports dynamic configuration from Firestore _system_config/email with process.env fallback.
 */

const admin = require("firebase-admin");
const nodemailer = require("nodemailer");
const { Resend } = require("resend");

function maskSecret(str) {
  if (!str || typeof str !== "string") return "";
  if (str.length <= 6) return "******";
  return str.substring(0, 3) + "*".repeat(Math.max(4, str.length - 7)) + str.substring(str.length - 4);
}

/**
 * Retrieves the effective email configuration:
 * Firestore _system_config/email takes precedence; otherwise falls back to environment variables.
 */
async function getEffectiveEmailConfig() {
  let dbConfig = null;
  try {
    if (admin.apps.length) {
      const snap = await admin.firestore().collection("_system_config").doc("email").get();
      if (snap.exists) {
        dbConfig = snap.data();
      }
    }
  } catch (err) {
    console.warn("[EmailService] Failed to read _system_config/email from Firestore:", err.message);
  }

  const provider = (dbConfig && dbConfig.provider) || process.env.EMAIL_PROVIDER || (process.env.RESEND_API_KEY ? "RESEND" : "SMTP");
  const resendApiKey = (dbConfig && dbConfig.resendApiKey) || process.env.RESEND_API_KEY || "";
  const senderEmail = (dbConfig && dbConfig.senderEmail) || process.env.SENDER_EMAIL || "SB-MESSMATE <onboarding@resend.dev>";
  const senderName = (dbConfig && dbConfig.senderName) || process.env.SENDER_NAME || "SB-MESSMATE";
  const verifiedDomain = (dbConfig && dbConfig.verifiedDomain) || process.env.VERIFIED_DOMAIN || "";
  const isEnabled = dbConfig ? dbConfig.isEnabled !== false : true;

  const smtpHost = (dbConfig && dbConfig.smtpHost) || process.env.SMTP_HOST || "smtp.gmail.com";
  const smtpPort = parseInt((dbConfig && dbConfig.smtpPort) || process.env.SMTP_PORT || "465", 10);
  const smtpSecure = (dbConfig && dbConfig.smtpSecure !== undefined) ? dbConfig.smtpSecure : (process.env.SMTP_SECURE !== "false");
  const smtpUser = (dbConfig && dbConfig.smtpUser) || process.env.SMTP_USER || "";
  const smtpPass = (dbConfig && dbConfig.smtpPass) || process.env.SMTP_PASS || "";

  return {
    provider,
    resendApiKey,
    senderEmail,
    senderName,
    verifiedDomain,
    isEnabled,
    smtpHost,
    smtpPort,
    smtpSecure,
    smtpUser,
    smtpPass
  };
}

/**
 * Returns safe public/masked configuration for the Owner Control Panel
 */
async function getMaskedEmailConfig() {
  const config = await getEffectiveEmailConfig();
  return {
    provider: config.provider,
    senderEmail: config.senderEmail,
    senderName: config.senderName,
    verifiedDomain: config.verifiedDomain,
    isEnabled: config.isEnabled,
    smtpHost: config.smtpHost,
    smtpPort: config.smtpPort,
    smtpSecure: config.smtpSecure,
    smtpUser: config.smtpUser ? config.smtpUser.replace(/(.{2})(.*)(@.*)/, "$1***$3") : "",
    isResendConfigured: Boolean(config.resendApiKey),
    isSmtpConfigured: Boolean(config.smtpUser && config.smtpPass),
    maskedResendApiKey: maskSecret(config.resendApiKey),
    maskedSmtpPass: maskSecret(config.smtpPass)
  };
}

/**
 * Sends a real transactional email via Resend or Nodemailer SMTP.
 */
async function sendTransactionalEmail({ to, subject, htmlText, textFallback }) {
  if (!to || !subject || !htmlText) {
    throw new Error("Missing required email fields (to, subject, htmlText)");
  }

  const config = await getEffectiveEmailConfig();

  if (!config.isEnabled) {
    return {
      success: false,
      provider: config.provider,
      error: "Email service is currently disabled in Owner Settings."
    };
  }

  // 1. Try Resend if selected or configured
  if (config.provider === "RESEND" && config.resendApiKey) {
    try {
      const resend = new Resend(config.resendApiKey);
      const data = await resend.emails.send({
        from: config.senderEmail,
        to: Array.isArray(to) ? to : [to],
        subject: subject,
        html: htmlText,
        text: textFallback || "Please enable HTML to view this email."
      });
      return { success: true, provider: "Resend", messageId: data.id };
    } catch (err) {
      console.error("[EmailService] Resend API error:", err);
      // Fall through to SMTP if configured
      if (!config.smtpUser || !config.smtpPass) {
        return {
          success: false,
          provider: "Resend",
          error: `Resend delivery failed: ${err.message}`
        };
      }
    }
  }

  // 2. Try Nodemailer SMTP
  if (config.smtpUser && config.smtpPass) {
    try {
      const transporter = nodemailer.createTransport({
        host: config.smtpHost,
        port: config.smtpPort,
        secure: config.smtpSecure,
        auth: {
          user: config.smtpUser,
          pass: config.smtpPass
        }
      });

      const info = await transporter.sendMail({
        from: config.senderEmail,
        to: to,
        subject: subject,
        html: htmlText,
        text: textFallback || "Please enable HTML to view this email."
      });

      return { success: true, provider: "Nodemailer/SMTP", messageId: info.messageId };
    } catch (err) {
      console.error("[EmailService] SMTP error:", err);
      return {
        success: false,
        provider: "Nodemailer/SMTP",
        error: `SMTP delivery failed: ${err.message}`
      };
    }
  }

  // 3. Fallback when credentials are not yet entered
  console.warn("[EmailService] No live credentials configured for Resend or SMTP.");
  return {
    success: false,
    provider: "NONE",
    requiresConfiguration: true,
    error: "No email provider credentials configured. Configure in Owner Control Panel or functions/.env"
  };
}

module.exports = {
  sendTransactionalEmail,
  getEffectiveEmailConfig,
  getMaskedEmailConfig,
  maskSecret
};
