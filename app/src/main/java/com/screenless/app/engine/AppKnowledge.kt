package com.screenless.app.engine

/** Every app is one or the other. There is no "maybe": the checker always makes the call. */
enum class Side { ALLOW, BLOCK }

/** What an app is for. The side decides whether it charges you up (calm) or drains you. */
enum class Kind(val label: String, val side: Side, val blurb: String) {
    CALLS("Calls & messaging", Side.ALLOW, "Talking to people. Not a feed."),
    BANKING("Banking & payments", Side.ALLOW, "Money in, money out, done."),
    MUSIC("Music & podcasts", Side.ALLOW, "Plays with the screen off."),
    MAPS("Maps & travel", Side.ALLOW, "Gets you somewhere, then lets you go."),
    AI("AI assistant", Side.ALLOW, "Ask a question, get an answer."),
    WORK("Work & notes", Side.ALLOW, "Made to get something done."),
    LEARN("Learning", Side.ALLOW, "Study, practise, get better."),
    HEALTH("Health", Side.ALLOW, "Looks after you."),
    TOOLS("Phone tools", Side.ALLOW, "Camera, files, clock and friends."),

    BROWSER("Browser", Side.ALLOW, "A way to look things up. Block it if it is your weak spot."),
    FOOD("Food & groceries", Side.ALLOW, "Order it, then put the phone down."),
    PLAIN("Everyday app", Side.ALLOW, "No ads, feeds or game engine found. Looks like a plain tool."),

    SHOPPING("Shopping", Side.BLOCK, "Endless browsing, built to make you buy."),
    INVEST("Trading & crypto", Side.BLOCK, "Checking prices all day is a habit."),
    COMMUNITY("Communities", Side.BLOCK, "Chat that can swallow an evening."),
    NEWS("News", Side.BLOCK, "Headlines never end."),
    HOOKY("Built to hook you", Side.BLOCK, "Ads and in-app purchases, with nothing saying it is a tool."),
    SOCIAL("Social feed", Side.BLOCK, "Built around an endless scroll."),
    SHORTS("Short videos", Side.BLOCK, "One more swipe, forever."),
    VIDEO("Video streaming", Side.BLOCK, "Autoplays the next thing."),
    GAME("Games", Side.BLOCK, "Designed to keep you playing."),
    BETTING("Betting & fantasy", Side.BLOCK, "Built to make you come back."),
    DATING("Dating", Side.BLOCK, "Swipe loops."),
    ADULT("Adult", Side.BLOCK, "Not for a focus app."),
}

/**
 * Apps we recognise by name. The longest matching package prefix wins, which is how
 * "YouTube Music" (allowed) can live next to "YouTube" (blocked).
 */
object AppKnowledge {
    private val t = HashMap<String, Kind>(512)

    private fun k(kind: Kind, vararg prefixes: String) {
        for (p in prefixes) t[p] = kind
    }

    /** Looks up [pkg] and its parent prefixes, most specific first. */
    fun lookup(pkg: String): Kind? {
        var p = pkg
        while (true) {
            t[p]?.let { return it }
            val i = p.lastIndexOf('.')
            if (i < 0) return null
            p = p.substring(0, i)
        }
    }

    val size: Int get() = t.size

    init {
        k(Kind.CALLS,
            "com.whatsapp", "org.telegram", "org.thunderdog.challegram", "org.thoughtcrime.securesms",
            "com.facebook.orca", "com.facebook.mlite", "com.google.android.apps.messaging", "com.android.mms",
            "com.samsung.android.messaging", "com.google.android.dialer", "com.android.dialer",
            "com.samsung.android.dialer", "com.truecaller", "com.viber.voip", "jp.naver.line.android",
            "com.tencent.mm", "com.kakao.talk", "com.imo.android.imoim", "com.google.android.apps.tachyon",
            "com.google.android.apps.meetings", "us.zoom.videomeetings", "com.microsoft.teams",
            "com.skype.raider", "com.skype.m2", "com.slack", "com.google.android.apps.dynamite",
            "com.google.android.gm", "com.google.android.apps.googlevoice", "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail", "ch.protonmail.android", "me.proton.android.mail",
            "com.samsung.android.email.provider", "com.cisco.webex.meetings", "im.vector.app",
            "com.google.android.contacts", "com.android.contacts", "com.samsung.android.app.contacts",
            "com.simplemobiletools.smsmessenger", "com.textra", "com.bsb.hike")

        k(Kind.BANKING,
            "com.phonepe.app", "net.one97.paytm", "com.google.android.apps.nbu.paisa.user", "in.org.npci.upiapp",
            "com.dreamplug.androidapp", "com.freecharge.android", "com.mobikwik_new", "com.sbi", "com.snapwork.hdfc",
            "com.hdfc", "com.csam.icici.bank.imobile", "com.icicibank", "com.axis.mobile", "com.msf.kbank.mobile",
            "com.paypal.android.p2pmobile", "com.venmo", "com.squareup.cash", "com.zellepay.zelle",
            "com.chase.sig.android", "com.wf.wellsfargomobile", "com.infonow.bofa", "com.citi", "com.usbank",
            "com.konylabs.capitalone", "com.capitalone", "com.americanexpress", "com.discoverfinancial", "com.ally",
            "com.barclays", "uk.co.hsbc", "co.uk.getmondo", "com.revolut.revolut", "com.transferwise.android",
            "de.number26.android", "com.starlingbank.android", "com.klarna.android", "com.payoneer.android",
            "com.eg.android.AlipayGphone", "com.samsung.android.spay", "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.pay", "com.myairtelapp", "com.cred", "com.bharatpe", "com.slice")

        k(Kind.MUSIC,
            "com.spotify", "com.google.android.apps.youtube.music", "com.apple.android.music", "com.amazon.mp3",
            "com.aspiro.tidal", "deezer.android.app", "com.soundcloud.android", "com.jio.media.jiobeats",
            "com.gaana", "com.bsbportal.music", "com.audible.application", "com.google.android.apps.podcasts",
            "au.com.shiftyjelly.pocketcasts", "fm.castbox.audiobook.radio.podcast", "com.shazam.android",
            "com.pandora.android", "tunein.player", "com.google.android.music", "com.sec.android.app.music",
            "com.android.music", "com.miui.player", "com.audiomack", "com.anghami", "com.hungama.myplay.activity",
            "com.maxmpz.audioplayer", "com.resso.app")

        k(Kind.MAPS,
            "com.google.android.apps.maps", "com.waze", "com.here.app.maps", "com.mapquest", "com.mmi.maps",
            "com.ubercab", "com.olacabs.customer", "in.redbus.android", "cris.org.in.prs.ima", "in.irctc",
            "com.makemytrip", "com.goibibo", "com.google.earth", "com.citymapper.app.release",
            "com.rapido.passenger", "com.lyft.android", "ee.mtakso.client", "com.grabtaxi.passenger",
            "com.booking", "com.airbnb.android", "net.skyscanner.android.main")

        k(Kind.AI,
            "com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard", "com.microsoft.copilot",
            "ai.perplexity.app.android", "com.deepseek.chat", "ai.x.grok", "ai.mistral.chat",
            "com.google.android.apps.labs.language.tailwind", "com.quora.poe", "com.poe.android")

        k(Kind.WORK,
            "com.google.android.apps.docs", "com.google.android.keep", "com.google.android.calendar",
            "com.google.android.apps.tasks", "com.google.android.apps.youtube.creator", "com.microsoft.office",
            "com.microsoft.todos", "com.microsoft.skydrive", "notion.id", "com.evernote", "com.todoist",
            "com.trello", "com.asana.app", "md.obsidian", "com.dropbox.android", "com.adobe.reader",
            "com.adobe.scan.android", "com.intsig.camscanner", "com.x8bit.bitwarden", "com.agilebits.onepassword",
            "com.lastpass.lpandroid", "com.github.android", "com.figma.mirror", "com.canva.editor",
            "com.samsung.android.app.notes", "com.samsung.android.calendar", "com.samsung.android.app.reminder",
            "com.facebook.pages.app", "com.facebook.adsmanager", "com.atlassian", "com.linear")

        k(Kind.LEARN,
            "com.duolingo", "org.khanacademy.android", "org.coursera.android", "com.udemy.android",
            "com.byjus.thelearningapp", "com.unacademyapp", "com.microblink.photomath", "org.wikipedia",
            "com.quizlet.quizletandroid", "com.ichi2.anki", "com.babbel.mobile.android.en",
            "com.memrise.android.memrisecompanion", "com.busuu.android.enc", "com.brilliant.android",
            "com.google.android.apps.classroom", "com.google.android.apps.translate", "com.sololearn",
            "co.brainly", "xyz.penpencil.physicswala", "org.edx.mobile")

        k(Kind.HEALTH,
            "com.google.android.apps.fitness", "com.fitbit.FitbitMobile", "com.strava", "com.myfitnesspal.android",
            "com.calm.android", "com.getsomeheadspace.android", "com.samsung.android.shealth",
            "com.huawei.health", "com.google.android.apps.healthdata")

        k(Kind.TOOLS,
            "com.google.android.apps.photos", "com.google.android.apps.nbu.files", "com.sec.android.gallery3d",
            "com.miui.gallery", "com.sec.android.app.myfiles", "com.google.android.apps.authenticator2",
            "com.azure.authenticator", "com.authy.authy", "com.google.android.googlequicksearchbox",
            "com.google.android.apps.recorder", "com.sec.android.app.voicenote", "com.google.android.deskclock",
            "com.google.android.apps.weather", "org.videolan.vlc", "com.nordvpn.android", "com.expressvpn.vpn",
            "com.google.android.apps.chromecast.app", "com.android.camera", "com.android.camera2",
            "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.google.android.calculator",
            "com.android.calculator2", "com.sec.android.app.popupcalculator", "org.zwanoo.android.speedtest",
            "com.google.android.apps.wellbeing", "com.mi.android.globalFileexplorer", "com.sec.android.app.clockpackage",
            "com.sec.android.app.samsungapps")

        k(Kind.BROWSER,
            "com.android.chrome", "org.mozilla.firefox", "org.mozilla.fenix", "com.brave.browser",
            "com.microsoft.emmx", "com.sec.android.app.sbrowser", "com.opera.browser", "com.opera.mini.native",
            "com.duckduckgo.mobile.android", "com.kiwibrowser.browser", "com.vivaldi.browser", "com.UCMobile.intl",
            "com.mi.globalbrowser", "com.android.browser", "com.microsoft.bing")

        k(Kind.SHOPPING,
            "com.amazon.mShop.android.shopping", "in.amazon.mShop.android.shopping", "com.flipkart.android",
            "com.myntra.android", "com.meesho.supply", "com.ebay.mobile", "com.walmart.android", "com.target.ui",
            "com.einnovation.temu", "com.zzkko", "com.alibaba.aliexpresshd", "com.nykaa",
            "com.ril.ajio", "com.olx.southasia", "com.etsy.android")

        // Errands: you open them to get one thing done.
        k(Kind.FOOD,
            "com.application.zomato", "in.swiggy.android", "com.ubercab.eats", "com.dd.doordash",
            "com.grubhub.android", "com.bigbasket.mobileapp", "com.grofers.customerapp", "com.zeptoconsumerapp",
            "com.dominos", "com.mcdonalds", "com.starbucks", "com.instacart")

        k(Kind.INVEST,
            "com.zerodha.kite3", "com.nextbillion.groww", "com.upstox", "in.upstox", "com.robinhood.android",
            "com.coinbase.android", "com.binance.dev", "com.wazirx", "com.coindcx", "com.etoro",
            "com.tradingview.tradingviewapp", "com.angelbroking", "com.paytmmoney", "com.indmoney")

        k(Kind.COMMUNITY,
            "com.discord", "com.linkedin.android", "ai.character.app", "com.guilded", "com.meetup", "com.nextdoor")

        k(Kind.NEWS,
            "com.google.android.apps.magazines", "flipboard.app", "com.microsoft.amp.apps.bingnews", "com.nis.app",
            "com.eterno", "com.samsung.android.app.spage", "com.cricbuzz.android", "com.july.cricinfo",
            "com.nytimes.android", "com.guardian", "bbc.mobile.news.ww", "com.toi.reader.activities")

        k(Kind.SOCIAL,
            "com.instagram", "com.facebook", "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage",
            "com.pinterest", "com.tumblr", "com.bereal.ft", "in.mohalla.sharechat", "com.vkontakte.android",
            "com.sina.weibo", "org.joinmastodon.android", "xyz.blueskyweb.app", "com.quora.android",
            "com.zhihu.android", "com.lemon8", "com.yik.yak", "com.threads")

        k(Kind.SHORTS,
            "com.zhiliaoapp.musically", "com.ss.android.ugc", "in.mohalla.video", "com.eterno.shortvideos",
            "com.kwai", "com.next.innovation.takatak", "com.openai.sora", "com.instagram.reels")

        k(Kind.VIDEO,
            "com.google.android.youtube", "com.google.android.apps.youtube.kids", "com.netflix", "com.amazon.avod",
            "com.disney", "in.startv.hotstar", "com.jio.media.ondemand", "com.jio.jioplay.tv", "com.sonyliv",
            "com.graymatrix.did", "tv.twitch.android.app", "com.hulu.plus", "com.hbo", "com.wbd.stream",
            "com.crunchyroll", "com.vimeo", "com.dailymotion", "com.google.android.videos", "tv.pluto.android",
            "com.apple.atve", "com.plexapp.android", "com.peacocktv.peacockandroid", "com.tubitv")

        k(Kind.GAME,
            "com.supercell", "com.king", "com.roblox", "com.mojang", "com.activision", "com.tencent.ig", "com.pubg",
            "com.dts.freefireth", "com.dts.freefiremax", "com.garena", "com.miHoYo", "com.HoYoverse", "com.ea",
            "com.gameloft", "com.innersloth", "com.kiloo", "com.imangi", "com.rovio", "com.nianticlabs",
            "com.playrix", "com.zynga", "com.mobile.legends", "com.epicgames", "com.nexon", "com.ubisoft",
            "com.miniclip", "com.outfit7", "com.netmarble", "com.lilithgame", "com.tencent.tmgp",
            "com.proximabeta", "com.moonton", "com.netease", "com.ludo.king", "com.google.android.play.games",
            "com.samsung.android.game.gamehome")

        k(Kind.BETTING, "com.app.dream11Pro", "com.dream11", "com.mpl.android", "com.winzo", "com.bet365Wrapper")

        k(Kind.DATING,
            "com.tinder", "com.bumble.app", "com.hinge.app", "co.hinge.app", "com.grindrapp.android",
            "com.badoo.mobile", "com.okcupid.okcupid", "com.coffeemeetsbagel", "com.happn.android")
    }
}
