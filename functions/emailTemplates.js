/**
 * SB-MESSMATE Professional HTML Email Templates
 * Responsive, dark modern glassmorphism styling with cyan and emerald accents.
 */

const baseStyles = `
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
  background-color: #0B0F19;
  color: #F8FAFC;
  margin: 0;
  padding: 0;
  -webkit-font-smoothing: antialiased;
`;

const containerStyles = `
  max-width: 580px;
  margin: 30px auto;
  background: #111827;
  border: 1px solid #1E293B;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 10px 30px rgba(6, 182, 212, 0.1);
`;

const headerHtml = `
  <div style="background: linear-gradient(135deg, #0F172A 0%, #1E293B 100%); padding: 28px 24px; text-align: center; border-bottom: 1px solid #334155;">
    <div style="display: inline-block; background: rgba(6, 182, 212, 0.15); border: 1px solid rgba(6, 182, 212, 0.4); padding: 8px 18px; border-radius: 24px; margin-bottom: 10px;">
      <span style="color: #38BDF8; font-weight: 800; font-size: 16px; letter-spacing: 1px;">SB-MESSMATE</span>
    </div>
    <div style="color: #94A3B8; font-size: 12px; font-weight: 500; text-transform: uppercase; letter-spacing: 1.5px;">
      Smart Mess Management & Community Platform
    </div>
  </div>
`;

const footerHtml = `
  <div style="padding: 24px; text-align: center; border-top: 1px solid #1E293B; background: #0F172A; font-size: 11px; color: #64748B; line-height: 18px;">
    <p style="margin: 0 0 6px 0;">This is an automated security transmission from <strong>SB-MESSMATE</strong>.</p>
    <p style="margin: 0;">If you did not request this verification, please ignore this email or secure your account.</p>
    <p style="margin: 8px 0 0 0; color: #475569;">© 2026 SB-MESSMATE Platform. All rights reserved.</p>
  </div>
`;

function renderOtpBox(otp, expiryMinutes = 10) {
  return `
    <div style="background: #1E293B; border: 1.5px dashed #06B6D4; border-radius: 12px; padding: 20px; text-align: center; margin: 24px 0;">
      <span style="display: block; font-size: 11px; text-transform: uppercase; color: #38BDF8; font-weight: 700; letter-spacing: 1.5px; margin-bottom: 6px;">Your 6-Digit Verification Code</span>
      <span style="font-size: 34px; font-weight: 900; letter-spacing: 8px; color: #F8FAFC; display: inline-block; padding: 4px 12px; text-shadow: 0 0 12px rgba(6, 182, 212, 0.6);">${otp}</span>
      <span style="display: block; font-size: 11px; color: #94A3B8; margin-top: 8px;">Valid for <strong>${expiryMinutes} minutes</strong> • Never share this OTP with anyone</span>
    </div>
  `;
}

/**
 * Admin Gmail Verification Template
 */
function getAdminVerificationEmail(name, otp, expiryMinutes = 10) {
  return `
    <!DOCTYPE html>
    <html>
    <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
    <body style="${baseStyles}">
      <div style="${containerStyles}">
        ${headerHtml}
        <div style="padding: 32px 28px;">
          <h2 style="color: #F8FAFC; font-size: 20px; margin-top: 0; font-weight: 700;">Admin Identity Verification</h2>
          <p style="color: #94A3B8; font-size: 14px; line-height: 22px;">
            Hello <strong>${name}</strong>,<br>
            You are registering as the <strong>Main Admin / Manager</strong> to initialize a new Mess community on SB-MESSMATE.
          </p>
          ${renderOtpBox(otp, expiryMinutes)}
          <p style="color: #94A3B8; font-size: 13px; line-height: 20px;">
            Enter this code in your SB-MESSMATE app to verify your Gmail address and generate your unique Mess Secret Key.
          </p>
        </div>
        ${footerHtml}
      </div>
    </body>
    </html>
  `;
}

/**
 * Member Gmail Verification Template
 */
function getMemberVerificationEmail(name, otp, messName, expiryMinutes = 10) {
  return `
    <!DOCTYPE html>
    <html>
    <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
    <body style="${baseStyles}">
      <div style="${containerStyles}">
        ${headerHtml}
        <div style="padding: 32px 28px;">
          <h2 style="color: #F8FAFC; font-size: 20px; margin-top: 0; font-weight: 700;">Resident Account Verification</h2>
          <p style="color: #94A3B8; font-size: 14px; line-height: 22px;">
            Hello <strong>${name}</strong>,<br>
            You have initiated a request to join <strong>${messName || "a Mess"}</strong> on SB-MESSMATE.
          </p>
          ${renderOtpBox(otp, expiryMinutes)}
          <p style="color: #94A3B8; font-size: 13px; line-height: 20px;">
            Please enter this verification code to confirm your email and submit your membership application to the Mess Manager.
          </p>
        </div>
        ${footerHtml}
      </div>
    </body>
    </html>
  `;
}

/**
 * Member Welcome / Approval Email Template
 */
function getMemberWelcomeEmail(name, messName, managerName, joiningDate) {
  return `
    <!DOCTYPE html>
    <html>
    <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
    <body style="${baseStyles}">
      <div style="${containerStyles}">
        ${headerHtml}
        <div style="padding: 32px 28px;">
          <div style="background: rgba(16, 185, 129, 0.15); border: 1px solid #10B981; border-radius: 8px; padding: 12px 16px; margin-bottom: 20px;">
            <span style="color: #34D399; font-weight: 700; font-size: 14px;">✔ Membership Approved & Activated</span>
          </div>
          <h2 style="color: #F8FAFC; font-size: 20px; margin-top: 0; font-weight: 700;">Welcome to ${messName}!</h2>
          <p style="color: #94A3B8; font-size: 14px; line-height: 22px;">
            Hello <strong>${name}</strong>,<br>
            Your application to join <strong>${messName}</strong> has been approved by the Manager (<strong>${managerName}</strong>).
          </p>
          <div style="background: #1E293B; border-radius: 10px; padding: 16px; margin: 20px 0;">
            <table style="width: 100%; border-collapse: collapse; font-size: 13px;">
              <tr>
                <td style="color: #94A3B8; padding: 4px 0;">Mess:</td>
                <td style="color: #F8FAFC; font-weight: 600; text-align: right;">${messName}</td>
              </tr>
              <tr>
                <td style="color: #94A3B8; padding: 4px 0;">Joining Date:</td>
                <td style="color: #38BDF8; font-weight: 600; text-align: right;">${joiningDate}</td>
              </tr>
              <tr>
                <td style="color: #94A3B8; padding: 4px 0;">Status:</td>
                <td style="color: #34D399; font-weight: 600; text-align: right;">Active Resident</td>
              </tr>
            </table>
          </div>
          <p style="color: #94A3B8; font-size: 13px; line-height: 20px;">
            Open the SB-MESSMATE app anytime to check your daily meals, track market expenditures, and view your personal ledger balance.
          </p>
        </div>
        ${footerHtml}
      </div>
    </body>
    </html>
  `;
}

/**
 * Join Request Rejection Email Template
 */
function getJoinRejectionEmail(name, messName, reason) {
  return `
    <!DOCTYPE html>
    <html>
    <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
    <body style="${baseStyles}">
      <div style="${containerStyles}">
        ${headerHtml}
        <div style="padding: 32px 28px;">
          <h2 style="color: #F8FAFC; font-size: 20px; margin-top: 0; font-weight: 700;">Join Request Update</h2>
          <p style="color: #94A3B8; font-size: 14px; line-height: 22px;">
            Hello <strong>${name}</strong>,<br>
            Your join request for <strong>${messName}</strong> was not approved at this time.
          </p>
          <div style="background: rgba(244, 63, 94, 0.1); border: 1px solid #F43F5E; border-radius: 10px; padding: 16px; margin: 20px 0;">
            <span style="display: block; font-size: 11px; text-transform: uppercase; color: #FB7185; font-weight: 700; margin-bottom: 4px;">Reason Provided by Manager</span>
            <span style="font-size: 13px; color: #F8FAFC;">${reason || "Mess capacity reached or verification criteria not met."}</span>
          </div>
          <p style="color: #94A3B8; font-size: 13px; line-height: 20px;">
            You can verify your details with the Manager or apply to another mess community.
          </p>
        </div>
        ${footerHtml}
      </div>
    </body>
    </html>
  `;
}

/**
 * Password Reset / Security Alert Email Template
 */
function getPasswordResetEmail(name, otp, expiryMinutes = 10) {
  return `
    <!DOCTYPE html>
    <html>
    <head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
    <body style="${baseStyles}">
      <div style="${containerStyles}">
        ${headerHtml}
        <div style="padding: 32px 28px;">
          <h2 style="color: #F8FAFC; font-size: 20px; margin-top: 0; font-weight: 700;">Password Reset Authorization</h2>
          <p style="color: #94A3B8; font-size: 14px; line-height: 22px;">
            Hello <strong>${name || "User"}</strong>,<br>
            A request was received to reset your password on SB-MESSMATE.
          </p>
          ${renderOtpBox(otp, expiryMinutes)}
          <p style="color: #94A3B8; font-size: 13px; line-height: 20px;">
            If you did not request a password reset, someone may be attempting to access your account. Please check your credentials immediately.
          </p>
        </div>
        ${footerHtml}
      </div>
    </body>
    </html>
  `;
}

module.exports = {
  getAdminVerificationEmail,
  getMemberVerificationEmail,
  getMemberWelcomeEmail,
  getJoinRejectionEmail,
  getPasswordResetEmail
};
