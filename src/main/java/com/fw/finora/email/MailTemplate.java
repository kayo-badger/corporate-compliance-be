package com.fw.finora.email;

import com.fw.finora.amqp.EmailType;
import com.fw.finora.amqp.SendMailDto;

public final class MailTemplate {

    private MailTemplate() {
    }

    public static String subject(EmailType type) {
        return switch (type) {
            case FIRSTPASSWORD -> "Welcome to BCMS - Your Account Has Been Created";
            case FORGOTPASSWORD -> "BCMS - Password Reset Request";
            case RESETPASSWORD -> "BCMS - Your Password Has Been Reset";
        };
    }

    public static String body(SendMailDto dto) {
        return switch (dto.getEmailType()) {
            case FIRSTPASSWORD -> accountCreated(dto.getEmail(), dto.getEmailContent());
            case FORGOTPASSWORD -> forgotPassword(dto.getEmail(), dto.getEmailContent());
            case RESETPASSWORD -> resetPassword(dto.getEmail(), dto.getEmailContent());
        };
    }

    private static String header(String title, String subtitle) {
        return """
                <tr>
                  <td style="background:linear-gradient(135deg,#0f7a3e 0%%,#16a34a 55%%,#15803d 100%%);background-color:#15803d;padding:36px 32px;text-align:center;">
                    <div style="font-size:28px;font-weight:800;letter-spacing:1px;color:#ffffff;line-height:1;text-align:center;">BCMS</div>
                    <div style="font-size:13px;font-weight:400;letter-spacing:0.3px;color:#dcfce7;margin-top:2px;text-align:center;">Compliance Registry</div>
                    <p style="margin:22px 0 6px;font-size:26px;font-weight:700;color:#ffffff;letter-spacing:0.2px;">%s</p>
                    <p style="margin:0;font-size:14px;font-weight:400;color:#dcfce7;opacity:0.95;">%s</p>
                  </td>
                </tr>
                """.formatted(escapeHtml(title), escapeHtml(subtitle));
    }

    private static String footer() {
        return """
                <tr>
                  <td style="padding:22px 32px 20px;text-align:center;border-top:1px solid #e5e7eb;background-color:#ffffff;">
                    <div style="height:1px;line-height:1px;font-size:1px;color:#ffffff;max-height:1px;overflow:hidden;mso-hide:all;">&nbsp;</div>
                    <table role="presentation" cellpadding="0" cellspacing="0" align="center" style="margin:0 auto 10px;">
                      <tr>
                        <td style="vertical-align:middle;">
                          <div style="width:22px;height:22px;background-color:#e8f5e9;border-radius:4px;text-align:center;line-height:22px;font-size:12px;font-weight:800;color:#15803d;display:block;">KB</div>
                        </td>
                        <td style="vertical-align:middle;padding:0 10px;font-size:13px;font-weight:700;"><a href="https://kayobadger.com" target="_blank" style="color:#15803d;text-decoration:none;font-weight:700;">kayobadger.com</a></td>
                        <td style="vertical-align:middle;padding:0 10px;border-left:1px solid #d1d5db;font-size:13px;font-weight:700;color:#374151;">BCMS</td>
                      </tr>
                    </table>
                    <p style="margin:0 0 4px;font-size:12px;color:#6b7280;">Questions? Contact your Kayobadger administrator.</p>
                    <p style="margin:0;font-size:11px;color:#9ca3af;">&copy; 2026 Kayobadger. All rights reserved.</p>
                  </td>
                </tr>
                """;
    }

    private static String layout(String preheader, String headerTitle, String headerSubtitle, String bodyInner) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                </head>
                <body style="margin:0;padding:0;background-color:#f0f4f1;font-family:Arial,Helvetica,sans-serif;">
                  <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">%s</div>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f0f4f1;padding:32px 16px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%%;border-radius:16px;overflow:hidden;background-color:#ffffff;border:1px solid #d1e7dd;">
                          %s
                          <tr>
                            <td style="padding:28px 32px 32px;">%s</td>
                          </tr>
                          %s
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(escapeHtml(preheader), header(headerTitle, headerSubtitle), bodyInner, footer());
    }

    private static String accountCreated(String email, String password) {
        String bodyInner = """
                <p style="margin:0 0 14px;font-size:14px;line-height:1.6;color:#374151;">
                  Hi <a href="mailto:%1$s" style="color:#15803d;font-weight:700;text-decoration:underline;text-underline-offset:3px;">%1$s</a>,
                </p>
                <p style="margin:0 0 22px;font-size:14px;line-height:1.7;color:#4b5563;">
                  Your BCMS account has been created. Sign in with the credentials below and set your own password after your first login.
                </p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border:1px solid #d1e7dd;border-radius:12px;overflow:hidden;margin-bottom:20px;">
                  <tr>
                    <td style="padding:16px 20px;border-bottom:1px solid #e5e7eb;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                        <tr>
                          <td width="44" style="vertical-align:middle;">
                            <div style="width:38px;height:38px;background-color:#e8f5e9;border-radius:8px;text-align:center;line-height:38px;font-size:16px;color:#15803d;">&#9993;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:10px;">
                            <p style="margin:0 0 3px;font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#6b7280;font-weight:600;">Email</p>
                            <p style="margin:0;font-family:Consolas,Menlo,monospace;font-size:14px;font-weight:700;color:#15803d;word-break:break-all;">
                              <a href="mailto:%1$s" style="color:#15803d;text-decoration:underline;text-underline-offset:3px;">%1$s</a>
                            </p>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="padding:16px 20px;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                        <tr>
                          <td width="44" style="vertical-align:middle;">
                            <div style="width:38px;height:38px;background-color:#e8f5e9;border-radius:8px;text-align:center;line-height:38px;font-size:15px;color:#15803d;">&#128274;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:10px;">
                            <p style="margin:0 0 3px;font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#6b7280;font-weight:600;">Temporary Password</p>
                            <p style="margin:0;font-family:Consolas,Menlo,monospace;font-size:16px;font-weight:700;color:#1f2937;letter-spacing:0.5px;">%2$s</p>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f0fdf4;border:1px solid #bbf7d0;border-radius:10px;">
                  <tr>
                    <td style="padding:14px 18px;">
                      <table role="presentation" cellpadding="0" cellspacing="0">
                        <tr>
                          <td style="vertical-align:top;padding-right:14px;border-right:2px solid #bbf7d0;">
                            <div style="width:28px;height:28px;text-align:center;line-height:28px;font-size:18px;color:#15803d;">&#128737;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:14px;font-size:13px;line-height:1.6;color:#14532d;">
                            For your security, please change this temporary password the first time<br>you sign in. Never share your credentials with anyone.
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
                """.formatted(escapeHtml(email), escapeHtml(password));

        return layout(
                "Welcome to BCMS - your account has been created.",
                "Welcome to BCMS",
                "We're glad to have you on board.",
                bodyInner);
    }

    private static String forgotPassword(String email, String code) {
        String greeting = email != null && !email.isBlank()
                ? "<p style=\"margin:0 0 14px;font-size:14px;line-height:1.6;color:#374151;\">Hi <a href=\"mailto:%s\" style=\"color:#15803d;font-weight:700;text-decoration:underline;\">%s</a>,</p>".formatted(escapeHtml(email), escapeHtml(email))
                : "";
        String bodyInner = """
                %s
                <p style="margin:0 0 22px;font-size:14px;line-height:1.7;color:#4b5563;">
                  We received a request to reset your BCMS password. Use the code below to verify your identity and set a new password. This code is valid for a limited time.
                </p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border:1px solid #d1e7dd;border-radius:12px;overflow:hidden;margin-bottom:20px;">
                  <tr>
                    <td style="padding:16px 20px;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                        <tr>
                          <td width="44" style="vertical-align:middle;">
                            <div style="width:38px;height:38px;background-color:#e8f5e9;border-radius:8px;text-align:center;line-height:38px;font-size:15px;color:#15803d;">&#128273;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:10px;">
                            <p style="margin:0 0 3px;font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#6b7280;font-weight:600;">Reset Code</p>
                            <p style="margin:0;font-family:Consolas,Menlo,monospace;font-size:22px;font-weight:800;color:#1f2937;letter-spacing:3px;">%s</p>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:#fffbeb;border:1px solid #fde68a;border-radius:10px;">
                  <tr>
                    <td style="padding:14px 18px;">
                      <table role="presentation" cellpadding="0" cellspacing="0">
                        <tr>
                          <td style="vertical-align:top;padding-right:14px;border-right:2px solid #fde68a;">
                            <div style="width:28px;height:28px;text-align:center;line-height:28px;font-size:16px;color:#92400e;">&#9888;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:14px;font-size:13px;line-height:1.6;color:#78350f;">
                            If you did not request this, please ignore this email or contact your administrator immediately. This code will expire shortly.
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
                """.formatted(greeting, escapeHtml(code));

        return layout(
                "BCMS password reset request - use the code below.",
                "Reset your password",
                "We're here to help you regain access.",
                bodyInner);
    }

    private static String resetPassword(String email, String password) {
        String greeting = email != null && !email.isBlank()
                ? "<p style=\"margin:0 0 14px;font-size:14px;line-height:1.6;color:#374151;\">Hi <a href=\"mailto:%s\" style=\"color:#15803d;font-weight:700;text-decoration:underline;\">%s</a>,</p>".formatted(escapeHtml(email), escapeHtml(email))
                : "";
        String bodyInner = """
                %s
                <p style="margin:0 0 22px;font-size:14px;line-height:1.7;color:#4b5563;">
                  Your BCMS password has been reset. A temporary password has been generated for you. Use it to log in and you will be asked to set a new password.
                </p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="border:1px solid #d1e7dd;border-radius:12px;overflow:hidden;margin-bottom:20px;">
                  <tr>
                    <td style="padding:16px 20px;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                        <tr>
                          <td width="44" style="vertical-align:middle;">
                            <div style="width:38px;height:38px;background-color:#e8f5e9;border-radius:8px;text-align:center;line-height:38px;font-size:15px;color:#15803d;">&#128274;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:10px;">
                            <p style="margin:0 0 3px;font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#6b7280;font-weight:600;">Temporary Password</p>
                            <p style="margin:0;font-family:Consolas,Menlo,monospace;font-size:16px;font-weight:700;color:#1f2937;letter-spacing:0.5px;">%s</p>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f0fdf4;border:1px solid #bbf7d0;border-radius:10px;">
                  <tr>
                    <td style="padding:14px 18px;">
                      <table role="presentation" cellpadding="0" cellspacing="0">
                        <tr>
                          <td style="vertical-align:top;padding-right:14px;border-right:2px solid #bbf7d0;">
                            <div style="width:28px;height:28px;text-align:center;line-height:28px;font-size:18px;color:#15803d;">&#128737;</div>
                          </td>
                          <td style="vertical-align:middle;padding-left:14px;font-size:13px;line-height:1.6;color:#14532d;">
                            For your security, please change this temporary password the first time you sign in. Never share your credentials with anyone.
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                </table>
                """.formatted(greeting, escapeHtml(password));

        return layout(
                "Your BCMS password has been reset.",
                "Password reset successful",
                "Your new credentials are ready.",
                bodyInner);
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
