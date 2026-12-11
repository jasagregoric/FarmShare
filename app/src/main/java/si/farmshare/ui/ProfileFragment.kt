package si.farmshare.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import si.farmshare.MainActivity
import si.farmshare.R
import si.farmshare.data.Repo
import si.farmshare.databinding.FragmentProfileBinding
import si.farmshare.util.LanguageSwitch
import si.farmshare.util.toast
import si.farmshare.util.userMessage

class ProfileFragment : Fragment() {

    private var _b: FragmentProfileBinding? = null
    private val b get() = _b!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentProfileBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val user = Repo.me() ?: return@launch
            val binding = _b ?: return@launch
            binding.email.text = user.email
            binding.role.text = getString(R.string.role_value, getString(user.roleEnum.labelRes))
            binding.inputName.setText(user.name)
            binding.inputPhone.setText(user.phone)
        }

        LanguageSwitch.bind(b.languageSwitch, requireContext())

        b.btnSave.setOnClickListener {
            val name = b.inputName.text.toString().trim()
            if (name.isEmpty()) {
                b.inputName.error = getString(R.string.err_required)
                return@setOnClickListener
            }
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    Repo.updateProfile(name, b.inputPhone.text.toString().trim())
                    context?.toast(getString(R.string.saved))
                } catch (e: Exception) {
                    context?.toast(e.userMessage())
                }
            }
        }

        b.btnLogout.setOnClickListener { (activity as? MainActivity)?.logout() }
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }
}
