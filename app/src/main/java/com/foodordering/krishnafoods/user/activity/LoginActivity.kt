/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.activity

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.animation.AnimationSet
import android.view.animation.AnimationUtils
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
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

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup UI
        setupEdgeToEdgeUI(binding.rootLayout, binding.logo, binding.footer)
        loadingDialog = LoadingDialog(this)
        signInClient = Identity.getSignInClient(this)

        setupAnimations()
        setupListeners()
        checkAutoLogin()
    }

    private fun setupListeners() {
        binding.btnGoogleSignIn.setOnClickListener {
            if (!binding.acceptTerms.isChecked) {
                showToast("Please accept Terms & Privacy Policy first.")
                return@setOnClickListener
            }
            if (NetworkUtil.isInternetAvailable(this)) {
                startGoogleSignIn()
            } else {
                NetworkUtil.showInternetDialog(this) { startGoogleSignIn() }
            }
        }

        // External Links
        binding.privacyPolicy.setOnClickListener { openExternalUrl("https://github.com/yashajaykadav/privacy-policy") }
        binding.termsOfService.setOnClickListener { openExternalUrl("https://github.com/yashajaykadav/privacy-policy") }
    }

    private fun checkAutoLogin() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            loadingDialog.show("Welcome back...")
            fetchUserProfile(currentUser)
        }
    }


    private fun startGoogleSignIn() {
        loadingDialog.show("Connecting to Google...")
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
                    showToast("Error launching sign-in: ${e.message}")
                }
            }
            .addOnFailureListener {
                loadingDialog.dismiss()
                showToast("Sign-in failed: ${it.message}")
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
                showToast("Google Error: ID Token missing")
            }
        } else {
            loadingDialog.dismiss()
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
                showToast("Authentication Failed: ${it.message}")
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
            showToast("Database Error: ${it.message}")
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

    private val animationHandler = Handler(Looper.getMainLooper())
    private var animationRunnable: Runnable? = null

    private fun setupAnimations() {
        val animationSet = AnimationSet(true).apply {
            addAnimation(AnimationUtils.loadAnimation(this@LoginActivity, R.anim.scale_up))
            addAnimation(AnimationUtils.loadAnimation(this@LoginActivity, R.anim.fade_in))
            addAnimation(AnimationUtils.loadAnimation(this@LoginActivity, R.anim.slide_up))
            duration = 1500
        }
        animationRunnable = Runnable {
            if (!isDestroyed && !isFinishing) {
                binding.logo.startAnimation(animationSet)
            }
        }.also { animationHandler.postDelayed(it, 500) }
    }

    override fun onDestroy() {
        animationRunnable?.let { animationHandler.removeCallbacks(it) }
        animationRunnable = null
        if (::loadingDialog.isInitialized && loadingDialog.isShowing()) {
            loadingDialog.dismiss()
        }
        super.onDestroy()
    }
}