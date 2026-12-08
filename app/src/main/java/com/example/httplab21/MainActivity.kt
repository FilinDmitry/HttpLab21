package com.example.httplab21

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

class MainActivity : AppCompatActivity() {

    private val client = OkHttpClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etName = findViewById<EditText>(R.id.etName)
        val btnLoad = findViewById<Button>(R.id.btnLoad)
        val progress = findViewById<ProgressBar>(R.id.progress)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val tvResult = findViewById<TextView>(R.id.tvResult)

        btnLoad.setOnClickListener {
            val name = etName.text.toString().trim().lowercase()
            if (name.isEmpty()) {
                etName.error = "Введите имя покемона"
                return@setOnClickListener
            }

            lifecycleScope.launch {
                progress.visibility = View.VISIBLE
                tvStatus.text = "Загрузка..."
                tvResult.text = ""
                try {
                    val (code, body) = loadPokemon(name)   // фоновый поток
                    progress.visibility = View.GONE
                    if (code in 200..299) {
                        tvStatus.text = "Код ответа: $code OK"
                        tvResult.text = parsePokemon(body)
                    } else {
                        // например 404 — покемона с таким именем нет
                        tvStatus.text = "Ошибка HTTP: $code"
                        tvResult.text = if (code == 404)
                            "Покемон \"$name\" не найден" else body
                    }
                } catch (e: IOException) {
                    progress.visibility = View.GONE
                    tvStatus.text = "Ошибка сети"
                    Toast.makeText(this@MainActivity,
                        "Нет соединения: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private suspend fun loadPokemon(name: String): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("https://pokeapi.co/api/v2/pokemon/$name")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { r ->
                r.code to (r.body?.string() ?: "")
            }
        }

    /** Разбор ответа: height, weight и список abilities */
    private fun parsePokemon(json: String): String = try {
        val obj = JSONObject(json)
        val sb = StringBuilder()
        sb.appendLine("Имя: ${obj.optString("name", "—")}")
        sb.appendLine("Рост (height): ${obj.optInt("height", -1)}")
        sb.appendLine("Вес (weight): ${obj.optInt("weight", -1)}")
        sb.appendLine()
        sb.appendLine("Способности (abilities):")
        val abilities = obj.optJSONArray("abilities")
        if (abilities != null) {
            for (i in 0 until abilities.length()) {
                val item = abilities.getJSONObject(i)
                val ability = item.getJSONObject("ability")
                val hidden = if (item.optBoolean("is_hidden")) " (hidden)" else ""
                sb.appendLine("  ${i + 1}. ${ability.optString("name", "?")}$hidden")
            }
        } else {
            sb.appendLine("  список пуст")
        }
        sb.toString()
    } catch (e: Exception) {
        "Некорректный JSON в ответе: ${e.message}"
    }
}
