package si.farmshare.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import si.farmshare.MainActivity
import si.farmshare.R
import si.farmshare.data.Repo
import si.farmshare.data.Role
import si.farmshare.databinding.ActivityRegisterBinding
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

class RegisterActivity : AppCompatActivity() {

    private lateinit var b: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(b.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        b.btnRegister.setOnClickListener { register() }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun register() {
        val name = b.inputName.text.toString().trim()
        val email = b.inputEmail.text.toString().trim()
        val phone = b.inputPhone.text.toString().trim()
        val pass = b.inputPassword.text.toString()
        val pass2 = b.inputPassword2.text.toString()
        val role = if (b.roleGroup.checkedButtonId == R.id.btnRoleFarmer) Role.FARMER else Role.BUYER

        listOf(b.inputName, b.inputEmail, b.inputPassword, b.inputPassword2).forEach { it.error = null }
        when {
            name.isEmpty() -> { b.inputName.error = getString(R.string.err_required); return }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> { b.inputEmail.error = getString(R.string.err_email); return }
            pass.length < 6 -> { b.inputPassword.error = getString(R.string.err_password_short); return }
            pass != pass2 -> { b.inputPassword2.error = getString(R.string.err_password_match); return }
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                Repo.register(name, email, pass, phone, role)
                toast(getString(R.string.registered))
                val intent = Intent(this@RegisterActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                startActivity(intent)
            } catch (e: Exception) {
                setLoading(false)
                toast(e.userMessage())
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        b.progress.visible(loading)
        b.btnRegister.isEnabled = !loading
    }
}
