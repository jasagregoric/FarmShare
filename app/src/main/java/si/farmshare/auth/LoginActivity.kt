package si.farmshare.auth

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import si.farmshare.MainActivity
import si.farmshare.R
import si.farmshare.data.Repo
import si.farmshare.databinding.ActivityLoginBinding
import si.farmshare.util.LanguageSwitch
import si.farmshare.util.userMessage
import si.farmshare.util.visible

class LoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(b.root)

        LanguageSwitch.bind(b.languageSwitch, this, showLabel = false)
        b.btnLogin.setOnClickListener { login() }
        b.btnRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun login() {
        val email = b.inputEmail.text.toString().trim()
        val password = b.inputPassword.text.toString()
        b.inputEmail.error = null
        b.inputPassword.error = null
        if (email.isEmpty()) { b.inputEmail.error = getString(R.string.err_required); return }
        if (password.isEmpty()) { b.inputPassword.error = getString(R.string.err_required); return }

        setLoading(true)
        lifecycleScope.launch {
            try {
                Repo.login(email, password)
                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                finish()
            } catch (e: Exception) {
                setLoading(false)
                b.inputPassword.error = getString(R.string.err_login) + "\n" + e.userMessage()
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        b.progress.visible(loading)
        b.btnLogin.isEnabled = !loading
        b.btnRegister.isEnabled = !loading
    }
}
