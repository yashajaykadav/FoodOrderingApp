/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.activity

import android.content.Intent
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.foodordering.krishnafoods.BuildConfig
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.ActivityLoginBinding
import com.foodordering.krishnafoods.user.util.LoadingDialog
import com.foodordering.krishnafoods.user.util.NavigationUtils
import com.foodordering.krishnafoods.user.util.NetworkUtil
import com.foodordering.krishnafoods.user.util.openExternalUrl
import com.foodordering.krishnafoods.user.util.setupEdgeToEdgeUI
import com.foodordering.krishnafoods.user.util.showToast
import com.google.android.gms.auth.api.identity.BeginSignInRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.SignInClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var signInClient: SignInClient
    private lateinit var loadingDialog: LoadingDialog
    private var isSigningIn = false

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup UI
        setupEdgeToEdgeUI(binding.rootLayout)
        loadingDialog = LoadingDialog(this)
        signInClient = Identity.getSignInClient(this)

        setupAnimations()
        setupListeners()
        checkAutoLogin()
    }

    private fun setupListeners() {
        binding.btnGoogleSignIn.setOnClickListener {
            if (isSigningIn) return@setOnClickListener
            if (!binding.acceptTerms.isChecked) {
                binding.termsError.visibility = View.VISIBLE
                return@setOnClickListener
            }
            NetworkUtil.requireInternet(this) { startGoogleSignIn() }
        }

        binding.acceptTerms.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) binding.termsError.visibility = View.GONE
        }

        setupTermsLinks()

        // External Links
        binding.privacyPolicy.setOnClickListener { openExternalUrl(getString(R.string.privacy_policy_url)) }
        binding.termsOfService.setOnClickListener { openExternalUrl(getString(R.string.terms_of_service_url)) }
    }

    private fun setupTermsLinks() {
        val fullText = getString(R.string.accept_terms)
        val spannable = SpannableString(fullText)

        fun linkify(label: String, urlRes: Int) {
            val start = fullText.indexOf(label)
            if (start < 0) return
            spannable.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    openExternalUrl(getString(urlRes))
                }

                override fun updateDrawState(ds: TextPaint) {
                    super.updateDrawState(ds)
                    ds.color = ContextCompat.getColor(this@LoginActivity, R.color.brand_primary)
                    ds.isUnderlineText = true
                }
            }, start, start + label.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        linkify(getString(R.string.privacy_policy), R.string.privacy_policy_url)
        linkify(getString(R.string.terms_of_service), R.string.terms_of_service_url)

        binding.acceptTerms.text = spannable
        binding.acceptTerms.movementMethod = LinkMovementMethod.getInstance()
    }

    private fun checkAutoLogin() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            loadingDialog.show("Welcome back...")
            fetchUserProfile(currentUser)
        }
    }


    private fun startGoogleSignIn() {
        isSigningIn = true
        binding.btnGoogleSignIn.isEnabled = false
        loadingDialog.show(getString(R.string.connecting_to_google))
        val signInRequest = BeginSignInRequest.builder()
            .setGoogleIdTokenRequestOptions(
                BeginSignInRequest.GoogleIdTokenRequestOptions.builder()
                    .setSupported(true)
                    .setServerClientId(BuildConfig.DEFAULT_WEB_CLIENT_ID)
                    .setFilterByAuthorizedAccounts(false)
                    .build()
            )
            .build()

        signInClient.beginSignIn(signInRequest)
            .addOnSuccessListener { result ->
                try {
                    googleSignInLauncher.launch(IntentSenderRequest.Builder(result.pendingIntent).build())
                } catch (e: Exception) {
                    loadingDialog.dismiss()
                    resetSignInButton()
                    showToast(getString(R.string.sign_in_launch_error))
                }
            }
            .addOnFailureListener {
                loadingDialog.dismiss()
                resetSignInButton()
                showToast(getString(R.string.sign_in_failed))
            }
    }

    private val googleSignInLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val credential = signInClient.getSignInCredentialFromIntent(result.data)
            val idToken = credential.googleIdToken
            if (idToken != null) {
                firebaseAuthWithGoogle(idToken)
            } else {
                loadingDialog.dismiss()
                resetSignInButton()
                showToast(getString(R.string.google_sign_in_error))
            }
        } else {
            loadingDialog.dismiss()
            resetSignInButton()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnSuccessListener { result ->
                result.user?.let { fetchUserProfile(it) }
            }
            .addOnFailureListener {
                loadingDialog.dismiss()
                resetSignInButton()
                showToast(getString(R.string.authentication_failed))
            }
    }


    private fun fetchUserProfile(user: FirebaseUser) {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            val token = if (task.isSuccessful) task.result else ""
            checkUserDatabase(user, token)
        }
    }

    private fun checkUserDatabase(user: FirebaseUser, fcmToken: String) {
        val userRef = firestore.collection("users").document(user.uid)

        userRef.get().addOnSuccessListener { document ->
            if (isDestroyed) return@addOnSuccessListener
            loadingDialog.dismiss()

            if (document.exists()) {

                if (fcmToken.isNotEmpty()) {
                    userRef.update("fcmToken", fcmToken)
                        .addOnFailureListener { e ->
                            android.util.Log.w("LoginActivity", "Failed to update FCM token", e)
                        }
                }

                // 2. Check Profile Completeness
                val isProfileComplete = !document.getString("contact").isNullOrEmpty() &&
                        !document.getString("shopName").isNullOrEmpty() &&
                        !document.getString("address").isNullOrEmpty()

                if (isProfileComplete) {

                    val role = document.getString("role")
                    NavigationUtils.navigateBasedOnRole(this, role)
                } else {

                    navigateToProfileSetup(user, fcmToken)
                }
            } else {


                navigateToProfileSetup(user, fcmToken)
            }
        }.addOnFailureListener {
            if (isDestroyed || isFinishing) return@addOnFailureListener
            loadingDialog.dismiss()
            resetSignInButton()
            showToast(getString(R.string.database_error))
        }
    }

    // Pass FCM Token to Setup so we can save it when the profile is actually created
    private fun navigateToProfileSetup(user: FirebaseUser, fcmToken: String) {
        val intent = Intent(this, ProfileSetupActivity::class.java)
        intent.putExtra("USER_NAME", user.displayName)
        intent.putExtra("USER_EMAIL", user.email)
        intent.putExtra("FCM_TOKEN", fcmToken)
        startActivity(intent)
        finish()
    }

    private fun resetSignInButton() {
        isSigningIn = false
        binding.btnGoogleSignIn.isEnabled = true
    }

    private fun setupAnimations() {
        val density = resources.displayMetrics.density
        val decelerate = DecelerateInterpolator()

        binding.logoCard.alpha = 0f
        binding.logoCard.scaleX = 0.85f
        binding.logoCard.scaleY = 0.85f
        binding.loginCard.alpha = 0f
        binding.loginCard.translationY = 24 * density
        binding.btnGoogleSignIn.alpha = 0f
        binding.footer.alpha = 0f

        binding.logoCard.animate()
            .alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(500)
            .setInterpolator(decelerate)
            .start()
        binding.loginCard.animate()
            .alpha(1f).translationY(0f)
            .setStartDelay(200)
            .setDuration(500)
            .setInterpolator(decelerate)
            .start()
        binding.btnGoogleSignIn.animate()
            .alpha(1f)
            .setStartDelay(450)
            .setDuration(400)
            .start()
        binding.footer.animate()
            .alpha(1f)
            .setStartDelay(550)
            .setDuration(400)
            .start()
    }

    override fun onDestroy() {
        if (::loadingDialog.isInitialized && loadingDialog.isShowing()) {
            loadingDialog.dismiss()
        }
        super.onDestroy()
    }
}
