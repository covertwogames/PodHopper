package au.com.shiftyjelly.pocketcasts.settings.privacy

/**
 * PodHopper: the Privacy Policy as shown inside the app, on the phone's Privacy screen and on the
 * car, which has no web browser to open it in. The wording is copied from the published policy at
 * podhopper.app/privacy and must stay identical to it. When the policy changes, replace this whole
 * file so the phone and the car change together.
 */
object PodHopperPrivacyText {
    const val TITLE = "PodHopper Privacy Policy"
    const val LAST_UPDATED = "Last updated: December 27, 2026"

    /** The opening paragraphs, before the first numbered section. */
    val intro: List<String> = listOf(
        "This policy explains what information PodHopper handles, why, and the choices you have. PodHopper is made by Cover Two Strategies LLC, doing business as Cover Two Games (\"we\", \"us\" or \"our\"). The policy covers the PodHopper apps for phones, tablets, watches, TVs and vehicles, our website at podhopper.app, and the sync service behind them.",
    )

    val sections: List<PodHopperPrivacySection> = listOf(
        PodHopperPrivacySection(
            heading = "1. The short version",
            blocks = listOf(
                PodHopperPrivacyBlock.Bullet(lead = null, text = "PodHopper shows no ads of its own, and has no ad tracking and no analytics or usage tracking."),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "We do not sell your information, and we do not share it for advertising."),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "You can use PodHopper without an account. If you do, the app sends us nothing about you or what you listen to."),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "If you create an account, we store what is needed to keep your devices in sync and your account secure."),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "You can delete your account, and what we hold with it, at any time."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "2. Using PodHopper without an account",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Everything stays on your device: your subscriptions, your Up Next queue, your listening history and progress, your downloads, your settings and your listening statistics. None of it is sent to us."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Your device still connects to podcast publishers and to a podcast directory in order to find and play podcasts. Section 6 explains what they receive."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "3. What we store when you have an account",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = "Your account details.", text = "Your email address and a password. Our sign-in provider stores the password in scrambled (hashed) form, so we cannot read it. We use your email address to sign you in, to confirm your account, to reset your password, and to tell you about your account or about important changes to the service."),
                PodHopperPrivacyBlock.Paragraph(lead = "What you sync.", text = "So that your devices stay in step, we store:"),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "your podcast subscriptions, as the feed address of each podcast;"),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "your progress in each episode you have played: which episode and podcast it is, how far in you are, how long it is, whether you have finished it, and when that last changed; and"),
                PodHopperPrivacyBlock.Bullet(lead = null, text = "your Up Next queue: the episodes in it, with their titles and addresses."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Your progress and your queue also carry a random id and the model name of the device that last changed them, which is how sync works out which device is newest."),
                PodHopperPrivacyBlock.Paragraph(lead = "Your signed-in devices.", text = "For each device signed in to your account we store what kind of device it is (phone, tablet, car, watch or TV), its model, the app version, when it signed in and when it was last active, and a random id the app made for that install. Our sign-in provider also records the IP address and the app and system version used each time a device signs in or renews its sign-in. We use this to show you your list of signed-in devices, to let you sign a device out, and to protect accounts from misuse. Devices running an older version of the app report less."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "When you sign a device out from that list, we keep that install's random id, with nothing else attached to it, so the device can find out it was removed and clear what it stored."),
                PodHopperPrivacyBlock.Paragraph(lead = "Codes for signing in a car, watch or TV.", text = "A car, watch or TV signs in by showing a short code that you enter on your phone. We store the code, the model name of the device that asked for it, and when it expires. A code stops working after ten minutes."),
                PodHopperPrivacyBlock.Paragraph(lead = "Your agreement to our Terms.", text = "The version of the Terms of Service you agreed to, when you agreed, the kind of device and app version you were using, and how you agreed, for example by ticking the box when you created your account."),
                PodHopperPrivacyBlock.Paragraph(lead = "Diagnostic logs, only if you send one.", text = "The apps keep an activity log on your device to help find problems. It never leaves your device without your say-so. If you choose the option in the app to share or upload logs, that log is sent to us. It can include the podcasts and episodes you played, playback and sync activity, error messages, and technical details such as your device model, system version and app version. It is stored privately under your account and used only to investigate problems."),
                PodHopperPrivacyBlock.Paragraph(lead = "Messages you send us.", text = "If you email us, we keep your message and address so we can reply and keep a record."),
                PodHopperPrivacyBlock.Paragraph(lead = "Our website.", text = "When you visit podhopper.app, the company that hosts the site receives the usual technical details of any web visit, such as your IP address and browser type, in order to deliver the pages."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "4. What stays on your device",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Your listening statistics, the charts and totals on your stats page, are worked out and kept on your device only. So are your downloaded episodes, your app settings, your search history, your filters and folders, and any files you add yourself. None of these are sent to us."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "PodHopper does not collect your location, your contacts, or information from your vehicle such as your speed or where you drive."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "5. How we use what we store",
            blocks = listOf(
                PodHopperPrivacyBlock.Bullet(lead = "To run the service you asked for:", text = "keeping your account working and your devices in sync."),
                PodHopperPrivacyBlock.Bullet(lead = "To keep the service safe and working:", text = "protecting accounts, preventing misuse, and finding and fixing problems."),
                PodHopperPrivacyBlock.Bullet(lead = "To keep a record:", text = "that you agreed to our Terms, and of what we said to each other if you contacted us."),
                PodHopperPrivacyBlock.Bullet(lead = "To meet legal obligations", text = "that apply to us."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "We do not use your information for advertising, and we do not build a profile of you."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "If you live somewhere that requires a legal basis for this, ours are: carrying out our agreement with you (your account and sync), our legitimate interest in running a safe and reliable service (security, troubleshooting and records), your consent (diagnostic logs, which are sent only when you choose to send them), and compliance with the law."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "6. Who else receives information",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = "Our hosting provider.", text = "The sync service runs on Supabase, a cloud database and sign-in provider, on servers in the United States. Supabase stores the information in Section 3 for us and sends the account emails, such as the one that resets your password. It acts on our instructions as our service provider."),
                PodHopperPrivacyBlock.Paragraph(lead = "Podcast publishers.", text = "PodHopper does not make or host podcasts. When you follow, refresh, stream or download a podcast, or load its artwork, your device connects directly to that podcast's publisher and to the hosting, measurement and advertising companies it uses. As with any internet connection, they receive your IP address, the name and version of the app, and what was requested. Many use this to count downloads or to choose which ads to insert. This happens whether or not you have an account. We do not control it, and it is covered by their policies, not this one. Some publishers still serve their feeds or audio over connections that are not encrypted."),
                PodHopperPrivacyBlock.Paragraph(lead = "The podcast directory.", text = "Search and the top charts come from Apple's public podcast directory. When you search, your search words are sent to Apple. When you browse the charts, your region is. Apple also receives your IP address, as with any connection. We do not attach your PodHopper account to these requests."),
                PodHopperPrivacyBlock.Paragraph(lead = "Casting.", text = "If you cast from a phone or tablet to another device, Google's Cast service is used, and Google handles that connection under its own policy."),
                PodHopperPrivacyBlock.Paragraph(lead = "App stores, device makers and networks.", text = "The store you got PodHopper from, the maker of your phone, watch, TV or vehicle, and your mobile network handle installs, updates and connections under their own policies. If you have chosen on your device to share diagnostics with them, they may show us combined statistics, such as how often the app crashed. Those reports do not identify you."),
                PodHopperPrivacyBlock.Paragraph(lead = "When the law requires it.", text = "We may disclose information if we are legally required to, or where it is needed to protect the rights, safety or property of our users, the public or ourselves."),
                PodHopperPrivacyBlock.Paragraph(lead = "If PodHopper changes hands.", text = "If the service is taken over by another company, your information may pass to it. It would remain covered by this policy unless you are told otherwise and given a choice."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "We do not sell your information, and we do not share it with advertisers or data brokers."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "7. Where your information is kept",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Our servers are in the United States. If you live elsewhere, your information is transferred to and stored in the United States, where data protection laws may differ from the laws where you live."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "8. How long we keep it",
            blocks = listOf(
                PodHopperPrivacyBlock.Bullet(lead = "Your account, what you sync, your device list and your Terms record:", text = "until you delete your account."),
                PodHopperPrivacyBlock.Bullet(lead = "A sign-in:", text = "until that device signs out or is signed out. We may also end sign-ins that have not been used for 60 days or longer."),
                PodHopperPrivacyBlock.Bullet(lead = "Codes for a car, watch or TV:", text = "they stop working after ten minutes."),
                PodHopperPrivacyBlock.Bullet(lead = "Diagnostic logs:", text = "only as long as we need them to look into the problem. You can ask us to delete yours at any time."),
                PodHopperPrivacyBlock.Bullet(lead = "Messages you send us:", text = "as long as needed to deal with your request and keep a record of it."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Routine backups kept by our hosting provider can hold a copy for a short time longer."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "9. Deleting your account and other choices",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = "Deleting your account.", text = "You can delete your account at any time in the app's settings or at covertwogames.com/podhopperdeleteaccount.html. Deleting it permanently removes your account, what you sync, your list of signed-in devices and your Terms record from our servers."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Diagnostic logs you sent us are stored separately. Tell us when you delete your account, or at any other time, and we will delete those too."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "What is stored on your own devices stays there until you clear it or remove the app. A car, watch or TV clears what it stored when it is signed out."),
                PodHopperPrivacyBlock.Paragraph(lead = "Other choices.", text = "You can use PodHopper without an account. You can sign any device out of your account from the list of signed-in devices. You never have to send a diagnostic log. You can export your subscriptions from the app at any time."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "10. Your rights",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Depending on where you live, you may have the right to ask for a copy of the information we hold about you, to have it corrected or deleted, to receive it in a portable form, to object to or limit how we use it, and to withdraw a consent you gave. You may also have the right to complain to your local data protection authority."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "To use any of these rights, email feedback@podhopper.app from the address on your account. We will answer within the time the law requires, and we will not treat you differently for asking."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "We do not sell or share personal information as those terms are used in California law. Because we do not track you across apps or websites, there is nothing for a Do Not Track or Global Privacy Control signal to switch off."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "11. Children",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "PodHopper is not directed at children under 13, and we do not knowingly collect their personal information. If you believe a child under 13 has created an account, email us and we will delete it. Our Terms of Service set the minimum age for an account."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "12. Security",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Connections between the apps and our service are encrypted. Passwords are stored only in hashed form. Each account can reach only its own information on our servers, and our hosting provider encrypts what it stores. The sign-in for each device is kept in the app's private storage on that device."),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "No system is perfectly secure, which is one reason we collect so little. If you think someone else has access to your account, tell us right away. If we learn of a breach that affects your information, we will tell you as the law requires."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "13. Changes to this policy",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "If this policy changes, we will post the new version here and update the date at the top. If a change is important, we will tell you in the app or by email before it takes effect."),
            ),
        ),
        PodHopperPrivacySection(
            heading = "14. Contact us",
            blocks = listOf(
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Cover Two Strategies LLC, doing business as Cover Two Games"),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "230 N. Washington Sq., Suite 101, Lansing, MI 48933"),
                PodHopperPrivacyBlock.Paragraph(lead = null, text = "Email: feedback@podhopper.app"),
            ),
        ),
    )
}

data class PodHopperPrivacySection(val heading: String, val blocks: List<PodHopperPrivacyBlock>)

/**
 * One piece of a section. [lead] is the short bold opening some paragraphs and bullets start with,
 * shown in front of [text] with a space between them.
 */
sealed interface PodHopperPrivacyBlock {
    val lead: String?
    val text: String

    data class Paragraph(override val lead: String?, override val text: String) : PodHopperPrivacyBlock

    data class Bullet(override val lead: String?, override val text: String) : PodHopperPrivacyBlock
}
