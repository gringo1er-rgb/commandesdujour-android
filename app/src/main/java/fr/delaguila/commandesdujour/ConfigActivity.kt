package fr.delaguila.commandesdujour

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class ConfigActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        if (Prefs.isConfigured() && !intent.getBooleanExtra("manual", false)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_config)

        val urlField = findViewById<EditText>(R.id.config_url)
        val tokenField = findViewById<EditText>(R.id.config_token)
        val status = findViewById<TextView>(R.id.config_status)

        urlField.setText(Prefs.baseUrl)
        tokenField.setText(Prefs.token)

        findViewById<Button>(R.id.config_test).setOnClickListener {
            Prefs.baseUrl = urlField.text.toString()
            Prefs.token = tokenField.text.toString()
            status.text = "Test en cours…"
            Api.get("ping") { result ->
                result.fold(
                    onSuccess = { json ->
                        val data = json.getJSONObject("data")
                        Prefs.shopName = data.optString("shop_name")
                        status.text = "Connecté à « ${data.optString("shop_name")} » (PrestaShop ${data.optString("ps_version")})"
                    },
                    onFailure = { e ->
                        status.text = "Échec : ${e.message}"
                    }
                )
            }
        }

        findViewById<Button>(R.id.config_save).setOnClickListener {
            val url = urlField.text.toString().trim()
            val token = tokenField.text.toString().trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                Toast.makeText(this, "L'URL doit commencer par https://", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (token.isEmpty()) {
                Toast.makeText(this, "Le token est vide.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Prefs.baseUrl = url
            Prefs.token = token
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        // Si une config valide existe déjà et qu'on revient ici, on ne bloque pas : l'utilisateur peut modifier.
    }
}
