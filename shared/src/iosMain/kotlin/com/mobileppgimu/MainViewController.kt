package com.mobileppgimu

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** iOS giriş noktası: Swift tarafı bu denetleyiciyi ekrana yerleştirir. */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController { App() }
