package com.premisave.developer.portal;

import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Optional;

/** Everything this service lets an administrator change, and which requests each feature switch stops. */
@Component
public class SettingsCatalog {

    /** A request a feature switch stops while it is off. [method] is * for any method, [pattern] is an Ant style path. */
    public record FeatureRoute(String method, String pattern, String feature, String message) {
        private static final AntPathMatcher MATCHER = new AntPathMatcher();

        boolean matches(String requestMethod, String path) {
            if (!"*".equals(method) && !method.equalsIgnoreCase(requestMethod)) {
                return false;
            }
            String clean = path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
            return MATCHER.match(pattern, clean);
        }
    }

    private final List<SettingDef> settings = List.of(
            SettingDef.url("developer.wallet.base-url", "Wallet service address", "Addresses", "Where the wallet service runs. The developer service calls it for merchants, onboarding and lookups.", "WALLET_SERVICE_URL"),
            SettingDef.url("developer.wallet.live-url", "Live wallet address", "Addresses", "Only when the live payments API runs as its own wallet deployment. Reset to use the wallet service address.", null),
            SettingDef.url("developer.wallet.sandbox-url", "Sandbox wallet address", "Addresses", "Only when the sandbox payments API runs as its own wallet deployment. Reset to use the wallet service address.", null),
            SettingDef.url("developer.mail.portal-base-url", "Developer portal address", "Addresses", "Where the developer portal is served. Emails link to this address plus /verify-email and /reset-password.", "DEVELOPER_PORTAL_URL"),
            SettingDef.text("developer.cors.allowed-origins", "Allowed web origins", "Addresses", "The sites allowed to call the portal API from a browser. Separate several with commas.", "DEVELOPER_PORTAL_ORIGINS"),

            SettingDef.text("email.support", "Support email", "Email", "Shown in the footer of every email.", "SUPPORT_EMAIL"),
            SettingDef.text("developer.mail.from", "Sender address", "Email", "The address verification and reset emails come from. Reset to let the mail server decide.", "DEVELOPER_MAIL_FROM"),
            SettingDef.whole("developer.mail.verification-ttl-hours", "Verification link life (hours)", "Email", "How long the link in a verification email works.", null, 1, 720),
            SettingDef.whole("developer.mail.reset-ttl-minutes", "Password reset link life (minutes)", "Email", "How long the link in a password reset email works.", null, 5, 1440),
            SettingDef.whole("developer.mail.resend-cooldown-seconds", "Wait before resending (seconds)", "Email", "How long a person waits before asking for another verification email.", null, 0, 3600),
            SettingDef.whole("developer.mail.max-per-hour", "Emails per person per hour", "Email", "The most verification or reset emails one person can ask for in an hour.", null, 1, 100),
            SettingDef.flag("developer.mail.require-verified-for-business", "Confirm email before adding a business", "Email", "A developer must confirm their email address before adding a business.", null),
            SettingDef.flag("developer.mail.notify-sign-in", "Email on every sign in", "Email", "Tell the owner about each successful sign in, with the time, device and network address.", "DEVELOPER_MAIL_NOTIFY_SIGN_IN"),
            SettingDef.flag("developer.mail.log-links", "Write email links to the log", "Email", "For local work only: writes verification and reset links to the log when no mail server is set. Never switch on in production.", "DEVELOPER_MAIL_LOG_LINKS"),

            SettingDef.whole("developer.security.max-failed-logins", "Failed sign ins before a lockout", "Security", "After this many wrong passwords in a row the account is locked.", null, 1, 100),
            SettingDef.whole("developer.security.lock-minutes", "Lockout length (minutes)", "Security", "How long a locked account stays locked.", null, 1, 10080),
            SettingDef.whole("developer.security.password-min-length", "Shortest password", "Security", "New passwords must be at least this long.", null, 8, 128),
            SettingDef.text("developer.security.admin-emails", "Administrator email addresses", "Security", "Accounts with these addresses become administrators of the developer portal when they sign in. Separate several with commas.", "DEVELOPER_ADMIN_EMAILS"),
            SettingDef.whole("developer.jwt.access-ttl-minutes", "Sign in session length (minutes)", "Security", "How long a developer stays signed in before the token expires.", null, 1, 1440),

            SettingDef.whole("developer.businesses.max-per-developer", "Businesses per developer", "Limits", "The most businesses one developer account can add.", "DEVELOPER_MAX_BUSINESSES", 1, 1000),
            SettingDef.whole("developer.apps.max-per-environment", "Apps per environment", "Limits", "The most sandbox or live apps one developer can have.", null, 1, 1000),
            SettingDef.whole("developer.keys.max-active-per-app", "Active keys per app", "Limits", "The most API keys an app can have at once.", null, 1, 100),
            SettingDef.whole("developer.keys.rotation-grace-hours", "Old key grace period (hours)", "Limits", "How long the old key keeps working after a rotation.", null, 0, 720),
            SettingDef.whole("developer.wallet.timeout-seconds", "Wallet call timeout (seconds)", "Limits", "How long a call to the wallet service may take before it is given up.", null, 1, 300),
            SettingDef.whole("developer.proxy.rate-limit-per-minute", "Payments API requests per minute", "Limits", "The most requests one key can make in a minute.", null, 1, 100000),
            SettingDef.whole("developer.proxy.max-body-bytes", "Largest request body (bytes)", "Limits", "Payments API requests larger than this are refused.", null, 1024, 104857600),
            SettingDef.whole("developer.proxy.max-upload-bytes", "Largest upload (bytes)", "Limits", "Payments API file uploads larger than this are refused.", null, 1024, 268435456),

            SettingDef.text("developer.cloudinary.folder", "Profile picture folder", "Profile pictures", "The Cloudinary folder profile pictures are stored under.", "CLOUDINARY_FOLDER"),
            SettingDef.whole("developer.cloudinary.max-bytes", "Largest profile picture (bytes)", "Profile pictures", "Pictures larger than this are refused. Never more than 10 MB.", "CLOUDINARY_MAX_BYTES", 10240, 10485760),

            SettingDef.feature(PortalSwitch.KEY, "Developer portal", "Shows the developer portal: its sign in page, its dashboard and every endpoint, including the payments API businesses call. Switched off, none of it can be reached and the app hides it."),
            SettingDef.feature("feature.developer-signup", "New developer accounts", "People can create a developer account."),
            SettingDef.feature("feature.business-applications", "Adding businesses", "Developers can add a new business."),
            SettingDef.feature("feature.app-creation", "Creating apps", "Developers can create sandbox and live apps."),
            SettingDef.feature("feature.api-keys", "Creating and rotating keys", "Developers can create API keys and rotate them."),
            SettingDef.feature("feature.app-transfers", "App transfers", "Developers can transfer an app to someone else, and claim one."),
            SettingDef.feature("feature.payments-api", "Payments API", "Businesses can call the payments API with their keys.")
    );

    private final List<FeatureRoute> routes = List.of(
            new FeatureRoute("POST", "/api/v1/auth/signup", "feature.developer-signup", "Creating developer accounts is switched off by an administrator for now."),
            new FeatureRoute("POST", "/api/v1/businesses", "feature.business-applications", "Adding businesses is switched off by an administrator for now."),
            new FeatureRoute("POST", "/api/v1/apps", "feature.app-creation", "Creating apps is switched off by an administrator for now."),
            new FeatureRoute("POST", "/api/v1/apps/*/keys", "feature.api-keys", "Creating API keys is switched off by an administrator for now."),
            new FeatureRoute("POST", "/api/v1/apps/*/keys/*/rotate", "feature.api-keys", "Rotating API keys is switched off by an administrator for now."),
            new FeatureRoute("POST", "/api/v1/apps/*/transfer", "feature.app-transfers", "App transfers are switched off by an administrator for now."),
            new FeatureRoute("POST", "/api/v1/transfers/**", "feature.app-transfers", "App transfers are switched off by an administrator for now."),
            new FeatureRoute("*", "/v1/**", "feature.payments-api", "The payments API is switched off by an administrator for now.")
    );

    public List<SettingDef> all() {
        return settings;
    }

    public Optional<SettingDef> find(String key) {
        return settings.stream().filter(d -> d.key().equals(key)).findFirst();
    }

    public List<FeatureRoute> routes() {
        return routes;
    }
}
