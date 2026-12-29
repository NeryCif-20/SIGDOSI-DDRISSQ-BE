package com.ddrissq.sigdosi.common.file.storage.authorization;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class FileAccessPolicy {

    private static final String ID = "[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}";
    private static final String FILENAME = "[a-zA-Z0-9][a-zA-Z0-9._-]*";

    private static final Pattern AVATAR = pattern("USERS/(%s)/%s".formatted(ID, FILENAME));
    private static final Pattern IMAGE = pattern("HEALTH_FACILITIES/%s/%s".formatted(ID, FILENAME));
    private static final Pattern PLAN = pattern(
            "HEALTH_FACILITIES/%s/PLANS/%s/%s".formatted(ID, ID, FILENAME));
    private static final Pattern ATTACHMENT = pattern(
            "HEALTH_FACILITIES/%s/REQUESTS/%s/%s".formatted(ID, ID, FILENAME));

    public boolean canAccess(String path, Authentication authentication) {
        Matcher avatar = AVATAR.matcher(path);
        if (avatar.matches()) {
            return avatar.group(1).equalsIgnoreCase(authentication.getName())
                    || hasAny(authentication, "USERS_READ", "REQUEST_COMMENTS_READ");
        }
        if (IMAGE.matcher(path).matches()) {
            return hasAny(authentication, "HEALTH_FACILITIES_READ");
        }
        if (PLAN.matcher(path).matches()) {
            return hasAny(authentication, "PLANS_READ");
        }
        return ATTACHMENT.matcher(path).matches()
                && hasAny(authentication, "REQUEST_ATTACHMENTS_READ");
    }

    private static Pattern pattern(String expression) {
        return Pattern.compile(expression);
    }

    private boolean hasAny(Authentication authentication, String... authorities) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(Arrays.asList(authorities)::contains);
    }
}
