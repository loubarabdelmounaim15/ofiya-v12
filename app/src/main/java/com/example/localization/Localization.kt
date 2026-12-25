package com.example.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val code: String, val displayName: String, val flag: String) {
    ES("es", "Español", "🇪🇸"),
    EN("en", "English", "🇬🇧"),
    FR("fr", "Français", "🇫🇷"),
    CA("ca", "Català", "🏴")
}

/**
 * Resolves the active app language from an explicitly persisted user preference.
 * Device locale is intentionally ignored so first launch always defaults to Spanish.
 */
fun resolveAppLanguage(
    savedLanguageCode: String?,
    @Suppress("UNUSED_PARAMETER") deviceLocaleTag: String? = null
): AppLanguage {
    if (savedLanguageCode.isNullOrBlank()) return AppLanguage.ES
    val normalized = savedLanguageCode.trim().lowercase(java.util.Locale.ROOT)
    return AppLanguage.entries.firstOrNull { it.code == normalized } ?: AppLanguage.ES
}

interface TranslationStrings {
    // App & Branding
    val appName: String
    val slogan: String
    val ofiYaDesc: String
    val exploreOfiYa: String

    // Onboarding
    val onboardingSkip: String
    val onboardingNext: String
    val onboardingStart: String
    val onboardingTitle1: String
    val onboardingDesc1: String
    val onboardingTitle2: String
    val onboardingDesc2: String
    val onboardingTitle3: String
    val onboardingDesc3: String

    // Auth & Onboarding
    val welcomeTitle: String
    val selectRole: String
    val loginTab: String
    val signupTab: String
    val fullNameLabel: String
    val emailLabel: String
    val passwordLabel: String
    val phoneLabel: String
    val craftCategoryLabel: String
    val hourlyRateSignupLabel: String
    val signInBtn: String
    val createAccountBtn: String
    val roleClientTitle: String
    val roleClientDesc: String
    val roleCraftsmanTitle: String
    val roleCraftsmanDesc: String
    val signInGoogle: String
    val checkEmailNotice: String
    val errorInvalidCredentials: String
    val errorEmailTaken: String
    val errorMissingFields: String
    val errorInvalidEmail: String
    val errorWeakPassword: String
    val errorGoogleUnavailable: String
    val errorGoogleNoAccount: String
    val errorGoogleClientIdMissing: String
    val errorGoogleProviderDisabled: String
    val errorSupabaseConfig: String
    val errorNetwork: String
    val signOut: String
    val signedInAs: String

    // Navigation & Tabs
    val navHome: String
    val navMap: String
    val navRequests: String
    val navChat: String
    val navProPanel: String
    val navProfile: String
    val navAdmin: String

    // Crafts
    val craftPlumber: String
    val craftElectrician: String
    val craftCarpenter: String
    val craftPainter: String
    val craftMason: String
    val craftTiler: String
    val craftLocksmith: String
    val craftHvac: String
    val craftGardener: String
    val craftCleaner: String
    val craftAppliances: String
    val craftMoving: String

    // Home & Search & Filters & States
    val searchPlaceholder: String
    val popularCategories: String
    val resetFilter: String
    val nearbyCraftsmen: String
    val availableCountSuffix: String
    val emptySearchResults: String
    val emptyCraftsmenCatalog: String
    val loadingLabel: String
    val retryBtn: String
    val refreshLabel: String
    val errorGenericLoad: String
    val seeAllCraftsmenBtn: String
    val verifiedBadge: String
    val ratingReviews: String
    val priceFrom: String
    val perHour: String
    val filterByCity: String
    val allCities: String
    val filtersBtn: String
    val minRatingFilter: String
    val maxDistanceFilter: String
    val availableTodayOnly: String
    val anyOption: String
    val listLabel: String
    val mapLabel: String
    val kmAway: String
    val sortByLabel: String
    val sortRecommended: String
    val sortTopRated: String
    val sortLowestPrice: String
    val sortNearest: String

    // Map View
    val mapTitle: String
    val mapSubtitle: String
    val mapCoverageBadge: String
    val mapActiveProsCount: String
    val openInGoogleMaps: String
    val viewProfile: String
    val enableGpsBtn: String
    val gpsPermissionRationale: String
    val mapPermissionDeniedHint: String
    val mapLoadingError: String
    val emptyMapCraftsmen: String
    val recenterMap: String
    val distanceAwayLabel: String

    // Craftsman Profile & Portfolio
    val aboutProTitle: String
    val standardRateLabel: String
    val experienceLabel: String
    val requestQuote: String
    val chatShort: String
    val serviceArea: String
    val coverageRadiusLabel: String
    val portfolio: String
    val noPortfolioYet: String
    val customerReviews: String
    val noReviewsYet: String

    // Booking Flow
    val newBookingTitle: String
    val jobDescription: String
    val jobDescriptionPlaceholder: String
    val attachPhotosLabel: String
    val addPhotosBtn: String
    val photosAttachedCount: String
    val dateTimeSectionTitle: String
    val selectDate: String
    val selectTime: String
    val locationSectionTitle: String
    val addressLabel: String
    val addressPlaceholder: String
    val postalCodeLabel: String
    val invalidPostalCodeError: String
    val cityLabel: String
    val urgencyLabel: String
    val urgencyNormal: String
    val urgencyUrgent: String
    val urgencyEmergency: String
    val submitRequest: String
    val requestSentSuccess: String
    val requestSentSubtitle: String
    val understoodBtn: String

    // Request Statuses & Lists & Completion Confirmation Code
    val requestsSubtitle: String
    val filterAll: String
    val filterPending: String
    val filterActive: String
    val filterCompleted: String
    val emptyRequests: String
    val preferenceLabel: String
    val leaveReviewBtn: String
    val statusPending: String
    val statusAccepted: String
    val statusInProgress: String
    val statusCompleted: String
    val statusCancelled: String
    val acceptRequest: String
    val declineRequest: String
    val markCompleted: String
    val clientConfirmationCodeLabel: String
    val shareCodeHint: String
    val enterConfirmationCodeTitle: String
    val enterConfirmationCodePrompt: String
    val confirmationCodeLabel: String
    val invalidConfirmationCodeError: String
    val confirmCompleteBtn: String

    // Chat & Messenger
    val chatSubtitle: String
    val typeMessage: String
    val send: String
    val callCraftsman: String
    val emptyChat: String
    val conversationsTitle: String
    val conversationsSubtitle: String
    val searchConversationsPlaceholder: String
    val emptyConversations: String
    val loadOlderMessagesBtn: String
    val sendingLabel: String
    val sendFailedLabel: String
    val retrySendBtn: String
    val offlineQueueBanner: String
    val realtimeConnectedLabel: String
    val unreadLabel: String
    val readReceiptRead: String
    val readReceiptSent: String

    // Reviews & Rating
    val ratingTitle: String
    val ratingPrompt: String
    val commentPlaceholder: String
    val submitReviewBtn: String

    // Notifications & Favourites
    val notificationsTitle: String
    val markAllReadDesc: String
    val pushActiveTitle: String
    val pushReadyStatus: String
    val pushPermissionNotice: String
    val enablePushBtn: String
    val openSystemNotificationSettingsBtn: String
    val emptyNotifications: String
    val favouritesTitle: String
    val emptyFavourites: String
    val removeFavouriteDesc: String

    // Craftsman Dashboard
    val statusLabel: String
    val statusAvailable: String
    val statusBusy: String
    val statusVacation: String
    val monthlyEarnings: String
    val earningsDelta: String
    val newRequestsMetric: String
    val pendingResponseLabel: String
    val activeJobs: String
    val inCalendarLabel: String
    val subscriptionBannerTitle: String
    val subscriptionBannerDesc: String
    val subscriptionRequiredBanner: String
    val subscriptionBlockedAcceptError: String
    val manageBtn: String
    val incomingRequests: String
    val agendaTitle: String
    val editProfileBtn: String
    val editProfileDialogTitle: String
    val bioLabel: String
    val hourlyRateLabel: String
    val serviceRadiusLabel: String
    val addPortfolioUrlLabel: String
    val noPendingRequests: String
    val noActiveJobs: String
    val approxEstimatePrefix: String

    // Subscription & Payment
    val subscriptionTitle: String
    val subscriptionPlan: String
    val trialFreeHeadline: String
    val trialFreeSubheadline: String
    val subscriptionPrice: String
    val trialDaysLeftPrefix: String
    val trialDaysLeftSuffix: String
    val trialActiveStatus: String
    val paidPlanActiveStatus: String
    val trialExpiredStatus: String
    val subscriptionPausedStatus: String
    val trialAlreadyUsedNote: String
    val benefitsTitle: String
    val benefit1: String
    val benefit2: String
    val benefit3: String
    val benefit4: String
    val benefit5: String
    val cancelSubscription: String
    val activatePaidPlanBtn: String
    val subscriptionManageTitle: String
    val subscriptionManageDesc: String
    val paymentDetails: String
    val ibanLabel: String
    val ibanPlaceholder: String
    val ibanNote: String
    val saveIban: String
    val ibanSavedNotice: String

    // Admin Panel
    val adminTitle: String
    val adminSubtitle: String
    val adminTabVerification: String
    val adminTabUsers: String
    val adminTabSubscriptions: String
    val adminTabTickets: String
    val adminTabReports: String
    val adminTabCategories: String
    val adminApprove: String
    val adminRevoke: String
    val adminResolveBtn: String
    val adminResolvedBadge: String
    val adminUsersSpain: String
    val adminCraftsmenCount: String
    val adminActiveSubs: String

    // Support & Settings & Legal
    val supportTitle: String
    val faqTitle: String
    val faqQ1: String
    val faqA1: String
    val faqQ2: String
    val faqA2: String
    val faqQ3: String
    val faqA3: String
    val faqQ4: String
    val faqA4: String
    val contactSupportTitle: String
    val subjectLabel: String
    val messageLabel: String
    val sendMessage: String
    val messageSent: String
    val editMyProfileBtn: String
    val languageSetting: String
    val notificationsToggle: String
    val privacyPolicy: String
    val privacyContent: String
    val termsOfService: String
    val privacyUrl: String
    val termsUrl: String
    val openPrivacyOnline: String
    val openTermsOnline: String
    val appVersion: String

    // In-App Update
    val updateAvailableTitle: String
    val updateMandatoryDesc: String
    val updateOptionalDesc: String
    val updateNowBtn: String
    val updateLaterBtn: String
    val releaseNotesTitle: String
    val checkUpdatesTitle: String
    val checkingUpdatesLabel: String
    val appUpToDateMsg: String
    val updateCheckErrorMsg: String
    val downloadingUpdateProgress: String
    val installUpdateBtn: String
    val installPermissionNeededDesc: String
    val openInstallSettingsBtn: String
    val downloadErrorFallback: String
    val openInBrowserBtn: String
    val signatureMismatchHint: String
    val apkIntegrityError: String

    // V1.4.0 300-Trade Directory & V2.3 Hubs
    val tradesDirectoryTitle: String
    val tradesSearchPlaceholder: String
    val viewAllTradesBtn: String
    val customerToolsTitle: String
    val customerToolsSubtitle: String
    val savedSearchesTab: String
    val maintenanceTab: String
    val successStoriesTab: String
    val privacyRequestsTab: String
    val savedSuccessLabel: String
    val emptySavedSearches: String
    val emptyReminders: String
    val emptySuccessStories: String
    val proToolsHubTitle: String
    val proToolsHubSubtitle: String
    val jobDiaryTab: String
    val quoteTemplatesTab: String
    val referralsTab: String
    val seasonalCampaignsTab: String
    val verifyIdentityTab: String
    val pdfExportTab: String
    val emptyDiary: String
    val emptyQuoteTemplates: String
    val emptyReferrals: String
    val emptyCampaigns: String
    val errorInvalidTaxId: String
    val submitVerificationBtn: String
    val adminQueuesTitle: String
    val adminQueuesSubtitle: String
    val disputesQueueTab: String
    val pushCampaignsTab: String
    val partnersTab: String
    val auditLogsTab: String
    val emptyQueueLabel: String

    // V1.5.0 Centralized V2.3 & Admin Action Labels
    val dueDateLabel: String
    val privacyTypeExport: String
    val privacyTypeDelete: String
    val privacyTypeRectify: String
    val hoursLabel: String
    val materialEurLabel: String
    val codePrefixLabel: String
    val promoPrefixLabel: String
    val vatIncludedLabel: String
    val exportPdfShortBtn: String
    val audienceAllLabel: String
    val audienceClientsLabel: String
    val audienceCraftsmenLabel: String
    val markSentBtn: String
    val statusApprovedLabel: String
    val statusRejectedLabel: String
    val statusPendingLabel: String
    val statusResolvedLabel: String
    val statusDraftLabel: String
    val statusSentLabel: String
    val errorInvalidDocTypeMismatch: String

    // V1.6.0 Validation, Feedback, Admin Summary & Release Notes
    val errorInvalidIban: String
    val errorInvalidPostalCode: String
    val errorSaveFailed: String
    val profileNotFoundLabel: String
    val emptyUsersLabel: String
    val emptyReportsLabel: String
    val euCountriesLabel: String
    val catalogTradesLabel: String
    val coreCategoriesLabel: String
    val releaseNotesV160: String

    // V1.7.0 Centralized V5 Cards, Booking, Rating, V2.3 Actions & Release Notes
    val ratingStarSingular: String
    val ratingStarPlural: String
    val dateOptionToday: String
    val dateOptionTomorrow: String
    val dateOptionSoon: String
    val dateOptionWeekend: String
    val offerExpiredLabel: String
    val offerExpiresInPrefix: String
    val workTimerTitle: String
    val liveEstimateLabel: String
    val timerStartLabel: String
    val timerPauseLabel: String
    val timerResetLabel: String
    val taxIdCheckTitle: String
    val taxIdValidFormat: String
    val taxIdInvalidFormat: String
    val csvExportTitle: String
    val csvExportSubtitleSuffix: String
    val csvExportButtonLabel: String
    val csvExportEmptyMsg: String
    val inviteEmailLabel: String
    val referralCodeInputLabel: String
    val createReferralBtn: String
    val markCompletedLabel: String
    val deleteActionLabel: String
    val partnerActiveLabel: String
    val partnerInactiveLabel: String
    val releaseNotesV170: String

    // V1.8.0 Updater Retry, Pro Verification Onboarding, Review Dedup, PDF Quote & RGPD Account Deletion
    val retryDownloadBtn: String
    val verifyIdentityBannerTitle: String
    val verifyIdentityBannerDesc: String
    val verifyNowBtn: String
    val reviewSubmittedBadge: String
    val shareQuotePdfBtn: String
    val relevanceSortNote: String
    val gdprDeleteAccountBtn: String
    val gdprDeleteConfirmTitle: String
    val gdprDeleteConfirmDesc: String
    val gdprDeleteSubmittedMsg: String
    val autoDetectedDocLabel: String
    val releaseNotesV180: String

    // V1.9.0 Offline Cache, Photo Picker Attachments, Disputes, Analytics, Saved Search Alerts & RGPD Export
    val offlineCachedBanner: String
    val offlineLastUpdatedPrefix: String
    val attachPhotoBtn: String
    val photoPreviewLabel: String
    val photoTooLargeError: String
    val photoUnsupportedFormatError: String
    val photoUploadError: String
    val photoViewFullDesc: String
    val uploadPortfolioPhotoBtn: String
    val removePortfolioPhotoDesc: String
    val portfolioPhotosLabel: String
    val searchAlertsToggle: String
    val matchingProsSuffix: String
    val runSearchBtn: String
    val shareReferralBtn: String
    val shareReferralMessagePrefix: String
    val exploreCampaignBtn: String
    val fileDisputeBtn: String
    val disputeReasonLabel: String
    val disputeSubmittedMsg: String
    val filterAllLabel: String
    val filterPendingLabel: String
    val filterResolvedLabel: String
    val adminAnalyticsTitle: String
    val adminVerifiedPctLabel: String
    val adminPaidSubsLabel: String
    val adminTrialSubsLabel: String
    val adminCompletedJobsLabel: String
    val adminEstGmvLabel: String
    val adminOpenDisputesLabel: String
    val privacyExportTitle: String
    val exportDataJsonBtn: String
    val exportDataCsvBtn: String
    val privacyExportError: String
    val releaseNotesV190: String

    // V1.10.0 Crash Recovery, Map Clustering/Radius, Pro Weekly Schedule, Request Reminders, Review Photos, Invoice PDF & Push Scheduling
    val crashRecoveredBanner: String
    val mapRadiusAllLabel: String
    val mapClusterGroupLabel: String
    val proScheduleTitle: String
    val proScheduleSubtitle: String
    val slotMorningLabel: String
    val slotAfternoonLabel: String
    val slotEmergencyLabel: String
    val sendReminderBtn: String
    val reminderSentMsg: String
    val reminderMessageTemplate: String
    val attachReviewPhotoBtn: String
    val invoiceNumberPrefix: String
    val pushScheduleLabel: String
    val pushScheduleNow: String
    val pushSchedule1h: String
    val pushScheduleTomorrow: String
    val pushPreviewTitle: String
    val releaseNotesV1100: String

    // V1.11.0 Google Sign-In nonce fix, detailed error diagnostics, browser OAuth fallback & string polish
    val errorGoogleDeveloperConfig: String
    val errorGoogleCancelled: String
    val errorGoogleNonceMismatch: String
    val googleBrowserFallbackBtn: String
    val googleRetryBtn: String
    val authErrorDetailPrefix: String
    val reviewPhotoAttachedLabel: String
    val releaseNotesV1110: String

    // V1.12.0 Auth timeout/cancel, FCM diagnostics, full support ticket flow & map GPS/clustering
    val errorGoogleTimeout: String
    val cancelLoadingBtn: String
    val fcmDiagnosticsTitle: String
    val fcmPermissionGranted: String
    val fcmPermissionDenied: String
    val fcmStateIdle: String
    val fcmStateFetching: String
    val fcmStateReady: String
    val fcmStatePlayServicesMissing: String
    val fcmStateConfigError: String
    val fcmStateNetworkError: String
    val fcmStateUnavailable: String
    val fcmSyncSynced: String
    val fcmSyncSyncing: String
    val fcmSyncFailed: String
    val fcmSyncIdle: String
    val fcmRetryBtn: String
    val supportCategoryLabel: String
    val supportCatTechnical: String
    val supportCatBooking: String
    val supportCatPayments: String
    val supportCatAccount: String
    val supportCatAbuse: String
    val supportCatOther: String
    val supportMyTicketsTitle: String
    val supportEmptyTickets: String
    val supportOfflineQueuedMsg: String
    val supportRetryPendingBtn: String
    val supportPendingBadge: String
    val supportInReviewBadge: String
    val supportReplyPlaceholder: String
    val supportReplyBtn: String
    val supportRepliesLabel: String
    val supportValidationSubjectShort: String
    val supportValidationMessageShort: String
    val supportValidationReplyEmpty: String
    val supportPhotoAttachedBadge: String
    val supportRemovePhotoBtn: String
    val mapGpsSearching: String
    val mapGpsDisabled: String
    val mapGpsUnavailable: String
    val mapOpenLocationSettingsBtn: String
    val mapClusterZoomInBtn: String
    val releaseNotesV1120: String

    // V1.13.0 Automatic browser OAuth fallback, Spanish default enforcement, registration polish & friendly errors
    val errorCityRequired: String
    val errorInvalidPhone: String
    val releaseNotesV1130: String

    // V1.14.0 Live schema alignment, error reporting, offline update clarity, booking confirmation & pending subscription
    val bookingSubmittingLabel: String
    val bookingSubmitError: String
    val subscriptionPendingApprovalStatus: String
    val subscriptionPendingApprovalNote: String
    val updateCheckOfflineMsg: String
    val adminTabErrors: String
    val adminErrorsTitle: String
    val adminErrorsEmpty: String
    val adminErrorsLoadFailed: String
    val adminErrorStatusInvestigating: String
    val adminErrorStatusResolved: String
    val adminErrorStatusIgnored: String
    val releaseNotesV1140: String

    // V1.15.0 Guest mode, WhatsApp support/first-100, local problem assistant, privacy/security & release polish
    val guestExploreBtn: String
    val guestLoginRequiredMsg: String
    val whatsappSupportBtn: String
    val whatsappFirst100Btn: String
    val first100CodeLabel: String
    val first100CodeHint: String
    val downloadInvoicePdfBtn: String
    val problemAssistantTitle: String
    val problemAssistantHint: String
    val safetyWarningGas: String
    val safetyWarningElectric: String
    val safetyWarningStructural: String
    val approxLocationBanner: String
    val compareProsBtn: String
    val rankingExplanationLabel: String
    val cancelRulesSummary: String
    val priceOfferOptionalLabel: String
    val beforeAfterTitle: String
    val beforeAfterHint: String
    val legalOwnerTitle: String
    val legalContactLabel: String
    val revokeAllSessionsBtn: String
    val allSessionsRevokedMsg: String
    val adminMfaReminder: String
    val passwordStrengthWeak: String
    val passwordStrengthMedium: String
    val passwordStrengthStrong: String
    val releaseNotesV1150: String

    // V1.16.0 Language Picker, Splash/Motion, Reduced Motion, Guest Polish & Admin Landing-Share
    val langPickerTitle: String
    val langPickerSubtitle: String
    val langPickerContinueBtn: String
    val splashSkipBtn: String
    val splashTagline: String
    val guestRequestsTitle: String
    val guestRequestsDesc: String
    val guestSignInCta: String
    val guestModeBadge: String
    val headerLanguageChipDesc: String
    val reducedMotionTitle: String
    val reducedMotionDesc: String
    val stepPendingLabel: String
    val stepAcceptedLabel: String
    val stepInProgressLabel: String
    val stepCompletedLabel: String
    val adminTabLandingPages: String
    val landingSectionTitle: String
    val landingBaseUrlLabel: String
    val landingBaseUrlPlaceholder: String
    val landingSaveUrlBtn: String
    val landingUrlSavedMsg: String
    val landingUrlInvalidError: String
    val landingConfigWarningBanner: String
    val landingCityFilterLabel: String
    val landingTradeFilterLabel: String
    val landingCityFilterHint: String
    val landingTradeFilterHint: String
    val landingCopyBtn: String
    val landingCopiedMsg: String
    val landingWhatsappBtn: String
    val landingShareBtn: String
    val landingQrBtn: String
    val landingPreviewBtn: String
    val landingQrDialogTitle: String
    val landingShareSheetTitle: String
    val releaseNotesV1160: String

    // V1.16.0 Owner Additions: Push Test, Preferences, Channels, Diagnostics & Admin Expanded
    val testPushBtn: String
    val testPushCardTitle: String
    val testPushTriggeredLocal: String
    val testPushEdgeResultPrefix: String
    val notifPrefsTitle: String
    val notifCatMessages: String
    val notifCatBookings: String
    val notifCatSubscriptions: String
    val notifCatSupport: String
    val notifCatAlerts: String
    val notifCatMarketing: String
    val notifQuietHoursTitle: String
    val notifQuietHoursDesc: String
    val notifMarketingCapNote: String
    val fcmSyncGuestPending: String
    val fcmLastSyncedPrefix: String
    val gmsAvailableLabel: String
    val gmsMissingFallbackLabel: String
    val adminTabBookings: String
    val adminTabMarketing: String
    val adminTabConfig: String
    val adminSearchHint: String
    val adminFilterAllRoles: String
    val adminFilterClients: String
    val adminFilterCraftsmen: String
    val adminFilterAdmins: String
    val adminRoleReadOnlyNote: String
    val adminBookingsEmpty: String
    val adminSubQueueTitle: String
    val adminSubApproveBtn: String
    val adminSubRejectBtn: String
    val adminSubRlsReadOnlyNote: String
    val adminAppVersionsTitle: String
    val adminAppVersionsEmpty: String
    val adminComposerTitle: String
    val adminComposerPreparedNotice: String
    val adminComposerCityPlaceholder: String
    val adminComposerTradePlaceholder: String
    val adminComposerDeepLinkLabel: String
    val adminComposerSendNowBtn: String
    val adminComposerScheduleBtn: String
    val adminComposerQueuedMsg: String
    val adminComposerScheduledMsg: String
    val adminDetailTitle: String
    val langPickerSubEs: String
    val langPickerSubCa: String
    val langPickerSubEn: String
    val langPickerSubFr: String
    val genericUserFallback: String

    // V1.17.0 Role Choice & Profile Switching
    val postLoginRolePromptTitle: String
    val postLoginRolePromptDesc: String
    val switchProfileTypeBtn: String
    val roleSwitchSuccessMsg: String

    // V1.19.0 Audit Fixes (DEF-05, DEF-06, DEF-08b, DEF-09, DEF-11)
    val adminMandatoryBadge: String
    val offlineSeedDemoBanner: String
    val completionCodeExpiredError: String
    val completionCodeLockedError: String
    val adminIbanSectionTitle: String
    val adminIbanMaskedHint: String
    val adminIbanRevealBtn: String
    val adminIbanHideBtn: String
    val adminIbanSavedMsg: String
    val adminIbanClearedMsg: String
    val landingBlockedPlaceholderNote: String
    val paymentDetailsTransferTitle: String
    val paymentBeneficiaryLabel: String
    val paymentBicLabel: String
    val paymentBankLabel: String
    val paymentReferenceLabel: String
    val paymentDetailsNotConfiguredMsg: String

    // Common
    val cancel: String
    val save: String
    val back: String
    val close: String
}

val LocalStrings = compositionLocalOf<TranslationStrings> { SpanishStrings }
val LocalLanguage = compositionLocalOf { AppLanguage.ES }

@Composable
fun ProvideLocalization(
    currentLanguage: AppLanguage,
    content: @Composable () -> Unit
) {
    val strings: TranslationStrings = when (currentLanguage) {
        AppLanguage.ES -> SpanishStrings
        AppLanguage.CA -> CatalanStrings
        AppLanguage.EN -> EnglishStrings
        AppLanguage.FR -> FrenchStrings
    }

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLanguage provides currentLanguage,
        content = content
    )
}
