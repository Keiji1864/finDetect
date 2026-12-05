package com.ghostteam.findetect;

import java.util.regex.Pattern;
import org.springframework.web.util.HtmlUtils;

final class MailTemplate {
    private static final Pattern CODE=Pattern.compile("(?<![0-9])[0-9]{6}(?![0-9])");
    static String render(String subject,String plain) {
        var match=CODE.matcher(plain);
        String content=HtmlUtils.htmlEscape(plain);
        if (match.find()) {
            String purpose=RegistrationCodes.SUBJECT.equals(subject) ? "регистрацию" : "смену пароля";
            content="Введите код в приложении, чтобы подтвердить "+purpose+"."
                    +"<p style='background:#fff0aa;color:#1e2e47;padding:18px;text-align:center;font:bold 34px monospace;letter-spacing:5px;border-radius:12px'>"
                    +match.group()+"</p><p>Код действует 10 минут. Никому его не сообщайте.</p>"
                    +"<p style='color:#586575'>Если вы не запрашивали код, просто проигнорируйте письмо.</p>";
        }
        return "<html lang='ru'><body style='margin:0;background:#f6f5f1;padding:24px 12px;font:16px/1.5 Arial,sans-serif;color:#1e2e47'>"
                +"<div style='max-width:460px;margin:auto;background:white;border-radius:16px;padding:24px;border-top:6px solid #f5ca40'>"
                +"<strong>FinDetect</strong><h2>"+HtmlUtils.htmlEscape(subject)+"</h2>"+content+"</div></body></html>";
    }
}
