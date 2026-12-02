package com.partnero

import android.content.Context
import android.net.Uri

/**
 * Claims Partnero referral codes from an Android app.
 *
 * Only the program's Program ID is used. Never put your Partnero API key in an app.
 */
public object Partnero {
    public const val VERSION: String = BuildConfig.VERSION_NAME

    /** The RevenueCat subscriber attribute Partnero reads when a purchase has no claimed customer. */
    public const val REVENUECAT_CODE_ATTRIBUTE: String = "partnero_code"

    /** The default for [configure]'s `baseUrl`. */
    public const val DEFAULT_BASE_URL: String = "https://app.partnero.com"
    private const val PREFERENCES_NAME = "com.partnero"

    @Volatile
    private var client: Client? = null

    /**
     * Call once at launch, before any claim, usually from `Application.onCreate`.
     * Records the first launch date the first time it runs.
     *
     * @param programId The program's Program ID, shown on its Integration page in Partnero.
     * @param baseUrl Overrides `https://app.partnero.com`, for example for staging.
     * @param referralParameter The query parameter that holds the code in your own referral links. Partnero app
     *   links are read either way.
     */
    @JvmStatic
    @JvmOverloads
    public fun configure(
        context: Context,
        programId: String,
        baseUrl: String = DEFAULT_BASE_URL,
        referralParameter: String = "aff",
    ) {
        configureClient(context, programId, baseUrl, referralParameter, wrapper = null)
    }

    /**
     * [configure] for the React Native and Flutter wrappers. [wrapper] names the wrapper and its version in the
     * User-Agent, such as `partnero-flutter/0.1.0`.
     */
    @PartneroWrapperApi
    @JvmStatic
    public fun configure(
        context: Context,
        programId: String,
        baseUrl: String,
        referralParameter: String,
        wrapper: String,
    ) {
        configureClient(context, programId, baseUrl, referralParameter, wrapper)
    }

    private fun configureClient(
        context: Context,
        programId: String,
        baseUrl: String,
        referralParameter: String,
        wrapper: String?,
    ) {
        val appContext = context.applicationContext ?: context
        client = Client(
            programId = programId.trim(),
            baseUrl = baseUrl,
            referralParameter = referralParameter.trim(),
            storage = SharedPreferencesStorage(appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)),
            installStorage = FileStorage(appContext.noBackupFilesDir),
            transport = HttpUrlConnectionTransport,
            installReferrer = PlayInstallReferrerSource(appContext),
            wrapper = wrapper,
        )
    }

    /**
     * Attributes [appUserId] to the partner who owns [code], a partner's referral link key or promotion code.
     *
     * Use the same ID your purchases are reported under, such as `Purchases.sharedInstance.appUserID`
     * once the user is identified. Anonymous RevenueCat IDs are rejected, because they change on reinstall.
     *
     * Pass [clickId] when the code came from a Partnero app link, so the customer is tied to the partner's click.
     * The click is ignored if it belongs to a different partner than the code.
     *
     * @throws PartneroException when Partnero refuses the claim or the input is not valid.
     * @throws java.io.IOException when Partnero could not be reached.
     */
    public suspend fun claim(
        code: String,
        appUserId: String,
        codeType: CodeType = CodeType.AUTO,
        clickId: String? = null,
    ): ClaimResult = requireClient().claim(code, appUserId, codeType, clickId)

    /**
     * Attributes [appUserId] to the partner whose app link was clicked, using the click ID alone.
     *
     * @throws PartneroException when Partnero refuses the claim or the input is not valid.
     * @throws java.io.IOException when Partnero could not be reached.
     */
    public suspend fun claimClick(clickId: String, appUserId: String): ClaimResult =
        requireClient().claim(null, appUserId, CodeType.AUTO, clickId)

    /** Claims the code and click ID in a referral or deep link. Returns `null` when the link has neither. */
    public suspend fun claim(uri: Uri, appUserId: String): ClaimResult? =
        requireClient().claimQuery(uri.encodedQuery, appUserId)

    /**
     * Claims the code and click ID from the Google Play install referrer, for users who installed through a
     * partner's app link or Play Store link. Runs once per install; later calls return `null` without a request.
     *
     * Call it after sign-in, once [appUserId] is known. A rate limit, server error or network failure
     * leaves it to try again on the next call. Any other refusal, such as an unknown code, is final.
     */
    public suspend fun claimFromInstallReferrer(appUserId: String): ClaimResult? =
        requireClient().claimFromInstallReferrer(appUserId)

    /** The code in a referral or deep link, or `null` when it has none. */
    @JvmStatic
    public fun code(uri: Uri): String? = requireClient().code(uri.encodedQuery)

    /** The click ID in a Partnero app link, or `null` when it has none. */
    @JvmStatic
    public fun clickId(uri: Uri): String? = requireClient().clickId(uri.encodedQuery)

    /**
     * Subscriber attributes for RevenueCat, so a purchase is still attributed if the claim never reached Partnero.
     *
     * ```kotlin
     * Purchases.sharedInstance.setAttributes(Partnero.revenueCatAttributes(code))
     * ```
     */
    @JvmStatic
    public fun revenueCatAttributes(code: String): Map<String, String> {
        val trimmed = code.trim()
        return if (trimmed.isEmpty()) emptyMap() else mapOf(REVENUECAT_CODE_ATTRIBUTE to trimmed)
    }

    private fun requireClient(): Client = client ?: throw PartneroException.NotConfigured()
}
