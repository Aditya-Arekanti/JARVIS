package dev.jarvis.screencast

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.HorizontalScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val projectionRequest = 7021
    private val audioPermissionRequest = 7022
    private val statusHandler = Handler(Looper.getMainLooper())
    private var pendingAudioStart: Runnable? = null
    private lateinit var voiceValue: TextView
    private lateinit var controlValue: TextView
    private lateinit var castValue: TextView
    private lateinit var missionValue: TextView
    private lateinit var missionDetail: TextView
    private lateinit var integrationValue: TextView
    private lateinit var commandInput: EditText
    private lateinit var commandOutput: TextView
    private lateinit var core: JarvisCoreView
    private lateinit var hudView: Mark85HudView
    private lateinit var hudResponse: TextView
    private lateinit var chatMessages: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var workspaceInput: EditText
    private lateinit var workspace: LinearLayout
    private lateinit var toolsScroll: ScrollView
    private val integrationExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var remoteMissionState: String? = null
    @Volatile private var remoteMissionDetail: String? = null

    private val cyan = Color.rgb(76, 224, 255)
    private val muted = Color.rgb(133, 166, 185)
    private val panel = Color.rgb(10, 24, 39)

    private fun prefs() = getSharedPreferences("friday_voice_session", MODE_PRIVATE)
    private fun sessionState(): String = prefs().getString("state", "IDLE") ?: "IDLE"

    private fun writeSessionState(state: String, detail: String) {
        prefs().edit().putString("state", state).putString("detail", detail)
            .putLong("updated_at", System.currentTimeMillis()).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 10, 18)
        window.navigationBarColor = Color.rgb(5, 10, 18)
        if (Build.VERSION.SDK_INT >= 23) {
            window.decorView.systemUiVisibility = 0
        }

        val scroll = ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.rgb(5, 12, 22), Color.rgb(7, 17, 29), Color.rgb(4, 10, 18)))
            clipToPadding = false
            setPadding(dp(20), dp(16), dp(20), dp(30))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "J.A.R.V.I.S."
            textSize = 27f
            letterSpacing = 0.06f
            setTextColor(cyan)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        top.addView(brand, LinearLayout.LayoutParams(0, dp(44), 1f))
        top.addView(label("LOCAL CORE", cyan, 10f))
        root.addView(top)

        val subtitle = label("PERSONAL INTELLIGENCE  ·  ANDROID SYSTEM", muted, 10f)
        subtitle.letterSpacing = 0.08f
        root.addView(subtitle)

        val navigation = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isVerticalScrollBarEnabled = false
        }
        val navigationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        navigation.addView(navigationRow)
        val sectionAnchors = linkedMapOf<String, View>()
        for (name in listOf("CORE", "SYSTEMS", "CONNECT", "COMMAND", "VOICE", "VISION")) {
            val navButton = Button(this).apply {
                text = name
                textSize = 10f
                isAllCaps = false
                minHeight = dp(36)
                minWidth = dp(0)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                minWidth = dp(76)
                setPadding(dp(13), 0, dp(13), 0)
                setTextColor(cyan)
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(panel)
                    setStroke(dp(1), Color.rgb(35, 106, 137))
                }
                setOnClickListener {
                    val anchor = sectionAnchors[name]
                    if (anchor != null) scroll.post { scroll.smoothScrollTo(0, anchor.top) }
                }
            }
            navigationRow.addView(navButton, LinearLayout.LayoutParams(-2, dp(36)).apply {
                marginEnd = dp(6)
            })
        }
        root.addView(navigation, LinearLayout.LayoutParams(-1, dp(44)).apply {
            topMargin = dp(9)
            bottomMargin = dp(3)
        })

        core = JarvisCoreView(this).apply {
            setState("IDLE")
            contentDescription = "Animated JARVIS intelligence core"
        }
        root.addView(core, LinearLayout.LayoutParams(-1, dp(246)).apply {
            topMargin = dp(10)
            bottomMargin = dp(6)
        })
        sectionAnchors["CORE"] = core

        val systemsTitle = sectionTitle("SYSTEM TELEMETRY")
        sectionAnchors["SYSTEMS"] = systemsTitle
        root.addView(systemsTitle)
        val systems = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.rgb(11, 25, 40))
                setStroke(dp(1), Color.rgb(28, 62, 83))
            }
        }
        voiceValue = addStatus(systems, "VOICE LINK", "STANDBY")
        controlValue = addStatus(systems, "SCREEN CONTROL", accessibilityStatus())
        castValue = addStatus(systems, "LIVE SCREEN", castStatus())
        missionValue = addStatus(systems, "ACTIVE MISSION", missionStatus())
        missionDetail = label("No mission is currently running.", muted, 10f).apply {
            setPadding(dp(13), 0, dp(13), dp(12))
        }
        systems.addView(missionDetail)
        root.addView(systems, cardParams())

        val connectorsTitle = sectionTitle("CONNECTED INTELLIGENCE // PLUGINS")
        sectionAnchors["CONNECT"] = connectorsTitle
        root.addView(connectorsTitle)
        val integrations = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.rgb(11, 25, 40))
                setStroke(dp(1), Color.rgb(28, 62, 83))
            }
            setPadding(dp(13), dp(10), dp(13), dp(12))
        }
        integrationValue = label("WAITING FOR LOCAL JARVIS BRIDGE", muted, 11f).apply {
            setLineSpacing(dp(4).toFloat(), 1f)
        }
        integrations.addView(integrationValue)
        root.addView(integrations, cardParams())
        root.addView(actionButton("REFRESH CONNECTION STATUS", false) { refreshIntegrations() })
        val connectorRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (providerRow in listOf(listOf("google", "github"), listOf("reddit", "youtube"), listOf("meta", "linkedin"))) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (provider in providerRow) {
                val connectButton = actionButton("CONNECT ${provider.uppercase()}", false) {
                    connectIntegration(provider)
                }
                connectButton.layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginEnd = dp(5)
                    topMargin = dp(6)
                }
                row.addView(connectButton)
            }
            connectorRows.addView(row)
        }
        root.addView(connectorRows, cardParams())
        root.addView(label("Each connection opens the provider's official consent page. Account credentials and OAuth tokens stay in Termux; JARVIS never sends them to this Android screen.", muted, 10f))

        val commandTitle = sectionTitle("MISSION CONTROL // DIRECT COMMAND")
        sectionAnchors["COMMAND"] = commandTitle
        root.addView(commandTitle)
        commandInput = EditText(this).apply {
            hint = "Tell JARVIS what you want done..."
            setHintTextColor(Color.rgb(103, 137, 157))
            setTextColor(Color.rgb(225, 244, 252))
            textSize = 14f
            maxLines = 3
            minLines = 1
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(panel)
                setStroke(dp(1), Color.rgb(35, 106, 137))
            }
        }
        root.addView(commandInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
        root.addView(actionButton("SEND COMMAND TO JARVIS", true) { submitCommand() })
        commandOutput = label("Mission responses will appear here.", muted, 11f).apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.rgb(6, 17, 29))
            }
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        root.addView(commandOutput, cardParams())
        root.addView(label("For multi-step work, ask JARVIS to create a plan first. Destructive or sensitive steps remain subject to approval.", muted, 10f))

        val voiceTitle = sectionTitle("VOICE // NEURAL INTERFACE")
        sectionAnchors["VOICE"] = voiceTitle
        root.addView(voiceTitle)
        root.addView(label("Start JARVIS in Termux, then connect this device. Your microphone and speaker connect directly to the local voice bridge.", muted, 13f))
        root.addView(actionButton("ESTABLISH VOICE LINK", true) { startVoiceSession() })
        root.addView(actionButton("DISCONNECT VOICE LINK", false) { stopVoiceSession() })

        val visionTitle = sectionTitle("OPTICAL // SCREEN AWARENESS")
        sectionAnchors["VISION"] = visionTitle
        root.addView(visionTitle)
        root.addView(label("Share your screen only when you approve the Android capture prompt. Screen control requires the JARVIS Accessibility service.", muted, 13f))
        root.addView(actionButton("ENABLE SCREEN CONTROL", false) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(actionButton("START LIVE SCREEN", true) {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), projectionRequest)
        })
        root.addView(actionButton("STOP LIVE SCREEN", false) {
            stopService(Intent(this, ScreenCastService::class.java))
            refreshDashboard()
            Toast.makeText(this, "Live screen stopped.", Toast.LENGTH_SHORT).show()
        })

        root.addView(sectionTitle("MISSION // EXECUTION CONTROL"))
        root.addView(label("Plan. Execute. Verify. JARVIS only marks a mission complete after its result is checked.", muted, 13f))
        root.addView(actionButton("OPEN ACCESSIBILITY SETTINGS", false) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        root.addView(label("STARK-CLASS PERSONAL INTELLIGENCE // ANDROID", muted, 9f).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setPadding(0, dp(24), 0, dp(6))
        })

        scroll.addView(root)
        toolsScroll = scroll
        scroll.visibility = View.GONE

        // MARK 85 JARVIS HUD workspace, based directly on the supplied reference.
        root.removeView(core)
        workspace = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(2, 10, 20), Color.rgb(3, 17, 32), Color.rgb(1, 8, 17)))
        }
        val masthead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        masthead.addView(label("MARK 85", Color.WHITE, 25f).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); letterSpacing = .025f
        }, LinearLayout.LayoutParams(0, dp(38), 1f))
        masthead.addView(label("J.A.R.V.I.S.  //  ONLINE", Color.rgb(0, 220, 255), 10f))
        workspace.addView(masthead)
        workspace.addView(label("SYSTEM DIAGNOSTICS", Color.rgb(0, 220, 255), 12f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); letterSpacing = .06f
        })
        hudView = Mark85HudView(this).apply { contentDescription = "MARK 85 JARVIS holographic intelligence core" }
        workspace.addView(hudView, LinearLayout.LayoutParams(-1, dp(340)).apply { topMargin = dp(2) })

        val diagnosticPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(Color.rgb(4, 20, 36))
                setStroke(dp(1), Color.rgb(0, 111, 157))
            }
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        fun diagnostic(name: String, value: String) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), 0, dp(3)) }
            row.addView(label(name, Color.rgb(185, 224, 244), 10f), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(value, Color.rgb(0, 220, 255), 10f).apply { gravity = Gravity.END; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) })
            diagnosticPanel.addView(row)
        }
        diagnostic("AI MODEL", "LOCAL")
        diagnostic("AI PROVIDERS", "CONFIGURED")
        diagnostic("VOICE LINK", "STANDBY")
        diagnostic("CONNECTED APPS", "MANAGE")
        diagnostic("MEMORY", "ON DEVICE")
        diagnostic("STORAGE", "LOCAL")
        diagnostic("SYSTEM STATUS", "READY")
        workspace.addView(diagnosticPanel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val voicePanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.rgb(3, 23, 42))
                setStroke(dp(1), Color.rgb(0, 133, 190))
            }
            setPadding(dp(10), dp(7), dp(10), dp(8))
        }
        voicePanel.addView(label("J.A.R.V.I.S.  AI CORE", Color.WHITE, 17f).apply {
            gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); letterSpacing = .08f
        })
        voicePanel.addView(label("VOICE INTERFACE  •  STANDBY", Color.rgb(0, 225, 255), 11f).apply {
            gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        val waveform = TextView(this).apply {
            text = "▁▂▁▃▂▅▃▂▆▃▂▇▄▂▅▃▁▃▅▂▆▃▂▇▃▂▅▂▃▆▂▁▅▃▂▇▃▂▅▂▆▃▁"
            gravity = Gravity.CENTER
            textSize = 19f
            letterSpacing = .045f
            setTextColor(Color.rgb(0, 222, 255))
            typeface = Typeface.create("monospace", Typeface.BOLD)
            setShadowLayer(dp(8).toFloat(), 0f, 0f, Color.rgb(0, 180, 255))
        }
        voicePanel.addView(waveform, LinearLayout.LayoutParams(-1, dp(55)))
        hudResponse = label("Say “Hey JARVIS”, or enter a command below.", Color.rgb(181, 220, 240), 11f).apply { gravity = Gravity.CENTER }
        voicePanel.addView(hudResponse)
        val stateRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        for (stateName in listOf("LISTENING", "THINKING", "PLANNING", "EXECUTING")) {
            val stateText = label(stateName, if (stateName == "LISTENING") Color.rgb(0, 220, 255) else Color.rgb(145, 183, 205), 8f).apply {
                gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setOnClickListener { hudView.setMode(stateName); hudResponse.text = "JARVIS STATE  •  $stateName" }
            }
            stateRow.addView(stateText, LinearLayout.LayoutParams(0, dp(34), 1f))
        }
        voicePanel.addView(stateRow)
        workspace.addView(voicePanel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })

        // Keep the existing conversation model alive for the Termux bridge; the HUD is the visible workspace.
        chatScroll = ScrollView(this)
        chatMessages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        chatScroll.addView(chatMessages)
        chatScroll.visibility = View.GONE
        addChatMessage("J.A.R.V.I.S.", "JARVIS core online. Awaiting your instruction.", false)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(5, 25, 42), 12, Color.rgb(0, 139, 190))
            setPadding(dp(10), dp(3), dp(5), dp(3))
        }
        workspaceInput = EditText(this).apply {
            hint = "Enter command for JARVIS…"; setHintTextColor(Color.rgb(105, 160, 184))
            setTextColor(Color.WHITE); textSize = 14f; maxLines = 2; minLines = 1; background = null
            setPadding(dp(3), dp(8), dp(3), dp(8))
        }
        composer.addView(workspaceInput, LinearLayout.LayoutParams(0, -2, 1f))
        val send = TextView(this).apply {
            text = "➤"; gravity = Gravity.CENTER; textSize = 20f; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.rgb(0, 218, 255)) }
            setOnClickListener { submitWorkspaceCommand() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(43), dp(43)))
        workspace.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(1, 8, 17)) }
        val workspaceScroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER; addView(workspace) }
        shell.addView(workspaceScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(toolsScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val backBar = TextView(this).apply {
            text = "◈   J.A.R.V.I.S. SYSTEMS"; gravity = Gravity.CENTER
            textSize = 10f; letterSpacing = .10f; setTextColor(Color.rgb(0, 220, 255))
            background = ColorDrawable(Color.rgb(2, 15, 28))
            setPadding(0, dp(11), 0, dp(11))
            setOnClickListener { toolsScroll.visibility = View.GONE; workspace.visibility = View.VISIBLE }
        }
        shell.addView(backBar, LinearLayout.LayoutParams(-1, dp(40)))
        setContentView(shell)
        refreshDashboard()
    }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int) = GradientDrawable().apply {
        cornerRadius = dp(radiusDp).toFloat()
        setColor(color)
        setStroke(dp(1), stroke)
    }

    private fun addChatMessage(sender: String, message: String, fromUser: Boolean) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (fromUser) Gravity.END else Gravity.START
            setPadding(dp(2), dp(5), dp(2), dp(5))
        }
        val who = label(sender.uppercase(), if (fromUser) Color.rgb(137, 174, 193) else Color.rgb(135, 224, 190), 8f)
        row.addView(who)
        val bubble = TextView(this).apply {
            text = message
            textSize = 13f
            setTextColor(Color.rgb(225, 239, 245))
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(
                if (fromUser) Color.rgb(20, 35, 48) else Color.rgb(9, 25, 37),
                13, if (fromUser) Color.rgb(42, 73, 89) else Color.rgb(27, 76, 81)
            )
            maxWidth = (resources.displayMetrics.widthPixels * .84f).toInt()
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        row.addView(bubble)
        chatMessages.addView(row, LinearLayout.LayoutParams(-1, -2))
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun submitWorkspaceCommand() {
        val command = workspaceInput.text.toString().trim()
        if (command.isBlank()) return
        workspaceInput.setText("")
        addChatMessage("YOU", command, true)
        addChatMessage("J.A.R.V.I.S.", "Processing your instruction…", false)
        core.setState("THINKING")
        hudView.setMode("THINKING")
        hudResponse.text = "PROCESSING INSTRUCTION…"
        integrationExecutor.execute {
            val answer = try {
                val connection = (URL("http://127.0.0.1:21339/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 60000
                    doOutput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    val payload = JSONObject().put("command", command).toString()
                    connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val result = JSONObject(stream.bufferedReader().use { it.readText() })
                    result.optString("response", result.optString("error", "JARVIS returned no response."))
                } finally { connection.disconnect() }
            } catch (_: Exception) {
                "I can't reach the Termux runtime right now. Start JARVIS in Termux and try again."
            }
            statusHandler.post {
                if (!isFinishing) {
                    if (chatMessages.childCount > 0) chatMessages.removeViewAt(chatMessages.childCount - 1)
                    addChatMessage("J.A.R.V.I.S.", answer, false)
                    hudResponse.text = answer
                    hudView.setMode("IDLE")
                    core.setState("ACTIVE")
                }
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun label(textValue: String, color: Int, size: Float) = TextView(this).apply {
        text = textValue
        textSize = size
        setTextColor(color)
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        letterSpacing = 0.09f
        setTextColor(cyan)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(0, dp(20), 0, dp(10))
    }

    private fun cardParams() = LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(6)
    }

    private fun addStatus(parent: LinearLayout, name: String, initial: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(9), dp(13), dp(9))
        }
        row.addView(label(name, muted, 11f), LinearLayout.LayoutParams(0, -2, 1f))
        val value = label(initial, cyan, 11f).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.END
        }
        row.addView(value)
        parent.addView(row)
        return value
    }

    private fun actionButton(title: String, primary: Boolean, action: () -> Unit) = Button(this).apply {
        text = title
        textSize = 12f
        letterSpacing = 0.015f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        isAllCaps = false
        setTextColor(if (primary) Color.rgb(3, 15, 25) else cyan)
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(if (primary) Color.rgb(83, 220, 244) else Color.rgb(13, 29, 45))
            if (!primary) setStroke(dp(1), Color.rgb(38, 83, 106))
        }
        minHeight = dp(50)
        setPadding(dp(16), dp(8), dp(16), dp(8))
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(8)
        }
    }

    private fun accessibilityStatus(): String {
        val expected = "$packageName/.ControlAccessibilityService"
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return if (enabled.split(':').any { it.equals(expected, true) }) "ENABLED" else "DISABLED"
    }

    @Suppress("DEPRECATION")
    private fun castStatus(): String {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val running = manager.getRunningServices(Int.MAX_VALUE).any {
            it.service.className == ScreenCastService::class.java.name
        }
        return if (running) "STREAMING" else "STANDBY"
    }

    private fun missionStatus(): String {
        val snapshot = JarvisMissionManager.snapshot(this)
        return if (snapshot.state.name == "IDLE") "NO ACTIVE MISSION" else snapshot.state.name
    }

    private fun refreshDashboard() {
        val state = sessionState()
        val detail = prefs().getString("detail", "") ?: ""
        voiceValue.text = when (state) {
            "CONNECTED" -> "CONNECTED"
            "CONNECTING" -> "CONNECTING"
            "FAILED" -> "LINK ERROR"
            "STOPPED" -> "DISCONNECTED"
            else -> "STANDBY"
        }
        controlValue.text = accessibilityStatus()
        castValue.text = castStatus()
        val mission = JarvisMissionManager.snapshot(this)
        val displayMissionState = remoteMissionState ?: missionStatus()
        missionValue.text = displayMissionState
        missionDetail.text = remoteMissionDetail
            ?: if (mission.state.name == "IDLE") "Ready for your next instruction." else mission.detail
        missionValue.setTextColor(when {
            displayMissionState.contains("FAILED") || displayMissionState.contains("APPROVAL") ||
                displayMissionState.contains("PAUSED") -> Color.rgb(255, 174, 86)
            displayMissionState.contains("COMPLETE") -> Color.rgb(105, 235, 170)
            else -> cyan
        })
        voiceValue.setTextColor(when (state) {
            "FAILED" -> Color.rgb(255, 174, 86)
            "CONNECTED" -> Color.rgb(105, 235, 170)
            else -> cyan
        })
        controlValue.setTextColor(if (controlValue.text == "ENABLED") Color.rgb(105, 235, 170) else Color.rgb(255, 174, 86))
        castValue.setTextColor(if (castValue.text == "STREAMING") Color.rgb(105, 235, 170) else muted)
        core.setState(when {
            state == "FAILED" || displayMissionState.contains("FAILED") ||
                displayMissionState.contains("APPROVAL") || displayMissionState.contains("PAUSED") -> "ALERT"
            state == "CONNECTED" -> "LISTENING"
            state == "CONNECTING" || displayMissionState.contains("QUEUED") ||
                mission.state.name == "PLANNING" || mission.state.name == "VERIFYING" -> "THINKING"
            displayMissionState.contains("RUNNING") || displayMissionState.contains("COMPLETE") ||
                mission.state.name == "EXECUTING" || mission.state.name == "COMPLETED" ||
                castValue.text == "STREAMING" -> "ACTIVE"
            else -> "IDLE"
        })
        val liveDetail = remoteMissionDetail
            ?: if (mission.state.name != "IDLE") mission.detail else detail
        statusHandler.removeCallbacks(refreshLoop)
        statusHandler.postDelayed(refreshLoop, 1000L)
    }

    private val refreshLoop = object : Runnable {
        override fun run() { refreshDashboard() }
    }

    private fun refreshMissionStatus() {
        integrationExecutor.execute {
            try {
                val connection = (URL("http://127.0.0.1:21339/missions/status")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 1800
                    readTimeout = 2200
                    useCaches = false
                }
                val payload = try {
                    if (connection.responseCode != 200) throw IllegalStateException("Mission status unavailable")
                    JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                } finally {
                    connection.disconnect()
                }
                val waiting = payload.optInt("waiting_approval")
                val pending = payload.optInt("pending_missions")
                val failed = payload.optInt("failed_missions")
                val paused = payload.optInt("paused_missions")
                val unverified = payload.optInt("unverified_missions")
                val completed = payload.optInt("completed_missions")
                val recent = payload.optJSONArray("recent_missions")
                val latest = if (recent != null && recent.length() > 0) recent.getJSONObject(recent.length() - 1) else null
                val latestStatus = latest?.optString("status", "")?.uppercase().orEmpty()
                remoteMissionState = when {
                    waiting > 0 || latestStatus == "WAITING_APPROVAL" -> "APPROVAL REQUIRED"
                    failed > 0 || latestStatus == "FAILED" -> "MISSION FAILED"
                    paused > 0 || latestStatus == "PAUSED_RECOVERY" -> "MISSION PAUSED"
                    unverified > 0 || latestStatus == "UNVERIFIED" -> "VERIFY RESULT"
                    latestStatus in setOf("RUNNING", "EXECUTING") -> "MISSION RUNNING"
                    pending > 0 || latestStatus == "PENDING" -> "MISSION QUEUED"
                    completed > 0 || latestStatus == "COMPLETED" -> "MISSION COMPLETE"
                    payload.optBoolean("running") -> "AUTONOMY ONLINE"
                    else -> "STANDBY"
                }
                val description = latest?.optString("description", "").orEmpty()
                val result = latest?.optString("result", "").orEmpty()
                remoteMissionDetail = when {
                    description.isNotBlank() && result.isNotBlank() -> "$description — $result".take(240)
                    description.isNotBlank() -> description.take(240)
                    payload.optBoolean("running") -> "Autonomy supervisor online. Waiting for events."
                    else -> "No autonomous mission is currently active."
                }
            } catch (_: Exception) {
                remoteMissionState = null
                remoteMissionDetail = null
            }
            statusHandler.post { if (!isFinishing) refreshDashboard() }
        }
    }

    private val missionRefreshLoop = object : Runnable {
        override fun run() {
            refreshMissionStatus()
            statusHandler.postDelayed(this, 15000L)
        }
    }

    private fun submitCommand() {
        val command = commandInput.text.toString().trim()
        if (command.isBlank()) {
            Toast.makeText(this, "Enter a command first.", Toast.LENGTH_SHORT).show()
            return
        }
        commandOutput.text = "JARVIS IS PROCESSING YOUR COMMAND..."
        integrationExecutor.execute {
            val rendered = try {
                val connection = (URL("http://127.0.0.1:21339/chat")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 60000
                    doOutput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    val payload = JSONObject().put("command", command).toString()
                    connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                    val response = JSONObject(stream.bufferedReader().use { it.readText() })
                    response.optString("response", response.optString("error", "JARVIS returned no response."))
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                "Unable to reach JARVIS. Confirm that the Termux runtime and local HTTP bridge are running."
            }
            statusHandler.post {
                if (::commandOutput.isInitialized) commandOutput.text = rendered
            }
        }
    }

    private fun refreshIntegrations() {
        integrationValue.text = "CHECKING LOCAL CONNECTOR STATUS..."
        integrationExecutor.execute {
            val rendered = try {
                val connection = (URL("http://127.0.0.1:21339/integrations/status")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 1800
                    readTimeout = 2200
                    useCaches = false
                }
                try {
                    if (connection.responseCode != 200) {
                        throw IllegalStateException("Bridge returned HTTP ${connection.responseCode}")
                    }
                    val payload = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val providers = payload.optJSONArray("providers")
                    if (providers == null || providers.length() == 0) {
                        "NO CONNECTORS REGISTERED"
                    } else {
                        buildString {
                            for (index in 0 until providers.length()) {
                                val provider = providers.getJSONObject(index)
                                val name = provider.optString("provider", "unknown").uppercase()
                                val state = when {
                                    provider.optBoolean("connected") -> "CONNECTED"
                                    provider.optString("connection_state") == "connecting" -> "AUTHORIZING"
                                    provider.optString("connection_state") == "failed" -> "AUTH FAILED"
                                    provider.optBoolean("configured") -> "READY TO AUTHORIZE"
                                    else -> "NEEDS APP CREDENTIALS"
                                }
                                append(name).append("  ·  ").append(state)
                                val error = provider.optString("connection_error")
                                if (error.isNotBlank()) append("\n  ").append(error.take(120))
                                if (index < providers.length() - 1) append('\n')
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                "TERMUX BRIDGE OFFLINE\nStart JARVIS in Termux to view live account status."
            }
            statusHandler.post {
                if (::integrationValue.isInitialized) integrationValue.text = rendered
            }
        }
    }

    private fun connectIntegration(provider: String) {
        Toast.makeText(this, "Starting ${provider.uppercase()} authorization...", Toast.LENGTH_SHORT).show()
        integrationExecutor.execute {
            val message = try {
                val connection = (URL("http://127.0.0.1:21339/integrations/connect")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 5000
                    doOutput = true
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    val payload = JSONObject().put("provider", provider).toString()
                    connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val response = JSONObject(stream.bufferedReader().use { it.readText() })
                    if (code in 200..299) {
                        "Opening the official ${provider.uppercase()} consent page. Complete authorization in your browser."
                    } else {
                        response.optString("error", "Could not start ${provider.uppercase()} authorization.")
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                "JARVIS bridge unavailable. Start the Termux runtime before connecting accounts."
            }
            statusHandler.post {
                if (!isFinishing) {
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    refreshIntegrations()
                }
            }
        }
    }

    private val integrationRefreshLoop = object : Runnable {
        override fun run() {
            refreshIntegrations()
            statusHandler.postDelayed(this, 15000L)
        }
    }

    private fun startVoiceSession() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), audioPermissionRequest)
            return
        }
        startVoiceSessionServices()
    }

    private fun startVoiceSessionServices() {
        try {
            writeSessionState("CONNECTING", "Starting JARVIS local voice services...")
            val bridge = Intent(this, OwnerCallBridgeService::class.java).apply {
                action = OwnerCallBridgeService.ACTION_START
            }
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(bridge) else startService(bridge)
            pendingAudioStart?.let { statusHandler.removeCallbacks(it) }
            val task = Runnable {
                try {
                    OwnerCallAudioService.start(this, "Hello, Captain. JARVIS is online. How may I assist?")
                    writeSessionState("CONNECTING", "Connecting to the local JARVIS audio bridge...")
                } catch (error: Exception) {
                    writeSessionState("FAILED", "Voice link failed: ${error.javaClass.simpleName}")
                }
                refreshDashboard()
            }
            pendingAudioStart = task
            statusHandler.postDelayed(task, 1000L)
            refreshDashboard()
        } catch (error: Exception) {
            writeSessionState("FAILED", "Could not start JARVIS: ${error.javaClass.simpleName}")
            refreshDashboard()
        }
    }

    private fun stopVoiceSession() {
        pendingAudioStart?.let { statusHandler.removeCallbacks(it) }
        pendingAudioStart = null
        stopService(Intent(this, OwnerCallAudioService::class.java))
        stopService(Intent(this, OwnerCallBridgeService::class.java))
        writeSessionState("STOPPED", "Voice link disconnected.")
        refreshDashboard()
    }

    override fun onResume() {
        super.onResume()
        refreshDashboard()
        if (::integrationValue.isInitialized) {
            refreshIntegrations()
            refreshMissionStatus()
            statusHandler.removeCallbacks(integrationRefreshLoop)
            statusHandler.postDelayed(integrationRefreshLoop, 15000L)
            statusHandler.removeCallbacks(missionRefreshLoop)
            statusHandler.postDelayed(missionRefreshLoop, 15000L)
        }
    }

    override fun onPause() {
        statusHandler.removeCallbacks(refreshLoop)
        statusHandler.removeCallbacks(integrationRefreshLoop)
        statusHandler.removeCallbacks(missionRefreshLoop)
        super.onPause()
    }

    override fun onDestroy() {
        statusHandler.removeCallbacksAndMessages(null)
        integrationExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == audioPermissionRequest) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceSessionServices()
            } else {
                writeSessionState("FAILED", "Microphone permission is required for voice conversations.")
                refreshDashboard()
            }
        }
    }

    @Deprecated("Activity result API retained for Android 10 compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != projectionRequest) return
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "Screen capture permission was not granted.", Toast.LENGTH_SHORT).show()
            return
        }
        val service = Intent(this, ScreenCastService::class.java).apply {
            action = ScreenCastService.ACTION_START
            putExtra(ScreenCastService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCastService.EXTRA_RESULT_DATA, data)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
        Toast.makeText(this, "JARVIS live screen starting.", Toast.LENGTH_SHORT).show()
        statusHandler.postDelayed(refreshLoop, 500L)
    }
}
