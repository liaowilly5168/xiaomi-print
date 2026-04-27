package com.xiaomi.print

import android.Manifest
import android.bluetooth.*
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.view.Gravity
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.*

class MainActivity : AppCompatActivity() {

    lateinit var textView: TextView

    private val printerName = "Printer001"
    private val uuid: UUID =
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        textView = TextView(this)
        textView.textSize = 22f
        textView.gravity = Gravity.CENTER
        setContentView(textView)

        checkPermissionAndRun()
    }

    private fun checkPermissionAndRun() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val need = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )

            val notGranted = need.filter {
                ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }

            if (notGranted.isNotEmpty()) {
                requestPermissions(notGranted.toTypedArray(), 1)
                textView.text = "請允許藍牙權限"
                return
            }
        }

        startPrintFlow()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startPrintFlow()
        } else {
            textView.text = "❌ 權限被拒絕"
        }
    }

    private fun startPrintFlow() {
        if (intent?.action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            textView.text = text ?: "沒有收到內容"
            text?.let { printText(it) }
        } else {
            textView.text = "測試列印中..."
            printText("小秘測試成功 老闆\n\n")
        }
    }

    private fun printText(msg: String) {
        Thread {
            try {
                runOnUiThread { textView.text = "🔍 搜尋印表機..." }

                val adapter = BluetoothAdapter.getDefaultAdapter()
                    ?: return@Thread

                val device = adapter.bondedDevices.firstOrNull {
                    it.name == printerName
                }

                if (device == null) {
                    runOnUiThread { textView.text = "❌ 找不到 Printer001" }
                    return@Thread
                }

                adapter.cancelDiscovery()

                runOnUiThread { textView.text = "🔗 連線中..." }

                val socket = device.createRfcommSocketToServiceRecord(uuid)
                socket.connect()

                runOnUiThread { textView.text = "🖨️ 列印中..." }

                val output: OutputStream = socket.outputStream

                // 初始化
                output.write(byteArrayOf(0x1B, 0x40))

                // 開中文模式（芯燁支援）
                output.write(byteArrayOf(0x1C, 0x26))

                Thread.sleep(100)

                // 🔥 中文正確編碼
                val items = listOf(
    Pair("高麗菜", "2顆"),
    Pair("紅蘿蔔", "3條"),
    Pair("馬鈴薯", "1袋"),
    Pair("超級大香菇", "10包")
)

val sb = StringBuilder()
sb.append("      訂單\n")
sb.append("----------------\n")

for ((name, qty) in items) {
    val padded = name.padEnd(12, ' ')
    sb.append(padded + qty + "\n")
}

sb.append("----------------\n\n")

output.write(sb.toString().toByteArray(Charset.forName("GB18030")))

                // 換行
                output.write("\n\n\n".toByteArray())

                // 🔥 強制出紙
                output.write(byteArrayOf(0x1D, 0x56, 0x00))

                output.flush()

                Thread.sleep(200)

                output.close()
                socket.close()

                runOnUiThread {
                    textView.text = "✅ 已列印（應該有出紙）"
                }

            } catch (e: Exception) {
                runOnUiThread {
                    textView.text = "❌ 錯誤: ${e.message}"
                }
            }
        }.start()
    }
}