import SwiftUI

struct AuthView: View {
    @ObservedObject var store: StoreViewModel

    @State private var emailInput: String = ""
    @State private var passwordInput: String = ""
    @State private var otpInput: String = ""
    @State private var fullNameInput: String = ""
    @State private var newPasswordInput: String = ""
    @State private var showEnvironmentSheet: Bool = false

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                Spacer(minLength: 16)

                VStack(spacing: 10) {
                    AaharNestLogoMark(size: 76)
                    Text("AaharNest")
                        .font(AaharNestTypography.editorialHeadline(28, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                    Text("Pure. Genuine. Authentic Indian.")
                        .font(AaharNestTypography.body(13.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }

                VStack(alignment: .leading, spacing: 16) {
                    headerForCurrentStep

                    if let error = store.authError, !error.isEmpty {
                        banner(text: error, isError: true)
                    }

                    if let notice = store.authNotice, !notice.isEmpty {
                        banner(text: notice, isError: false)
                    }

                    stepContent
                }
                .padding(20)
                .background(AaharNestColors.pureWhite)
                .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                )

                Button {
                    store.continueAsGuest()
                } label: {
                    HStack(spacing: 6) {
                        Text("Browse AaharNest Store")
                        Image(systemName: "arrow.right")
                            .font(.system(size: 12, weight: .semibold))
                    }
                    .font(AaharNestTypography.body(14, weight: .semibold))
                    .foregroundColor(AaharNestColors.primaryGreen)
                    .padding(.vertical, 10)
                }
                .accessibilityIdentifier("guest_browse_button")

                Button {
                    showEnvironmentSheet = true
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "server.rack")
                            .font(.system(size: 11))
                        Text("API: \(store.session.environment.label)")
                    }
                    .font(AaharNestTypography.body(12))
                    .foregroundColor(AaharNestColors.mutedSageText)
                }

                Spacer(minLength: 24)
            }
            .padding(.horizontal, 20)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .sheet(isPresented: $showEnvironmentSheet) {
            EnvironmentConfigSheet(store: store)
        }
    }

    @ViewBuilder
    private var headerForCurrentStep: some View {
        switch store.authStep {
        case .emailEntry:
            Text("Sign in or create account")
                .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text("Enter your email address. Returning customers can use password or OTP; new members get an instant OTP.")
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.mutedSageText)
        case .passwordSignIn(let email):
            Text("Welcome back")
                .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text("Signing in as \(email)")
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.mutedSageText)
        case .otpVerification(let email, let isNewAccount, let infoBanner):
            Text(isNewAccount ? "Create your account" : "Verify OTP")
                .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text(infoBanner ?? "Enter the verification code sent to \(email).")
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.mutedSageText)
        case .forgotPasswordRequest:
            Text("Reset password")
                .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text("We will send a verification code to your registered email.")
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.mutedSageText)
        case .forgotPasswordReset(let email, let infoBanner):
            Text("Set new password")
                .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)
            Text(infoBanner ?? "Enter the reset code sent to \(email).")
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.mutedSageText)
        }
    }

    @ViewBuilder
    private var stepContent: some View {
        switch store.authStep {
        case .emailEntry:
            VStack(alignment: .leading, spacing: 12) {
                styledTextField("Email address", text: $emailInput, keyboard: .emailAddress)

                primaryButton("Continue") {
                    Task { await store.checkEmailAndProceed(emailInput) }
                }
            }

        case .passwordSignIn(let email):
            VStack(alignment: .leading, spacing: 12) {
                SecureField("Password", text: $passwordInput)
                    .textContentType(.password)
                    .padding(13)
                    .background(AaharNestColors.softCream)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                    )

                primaryButton("Sign In") {
                    Task { await store.signInWithPassword(email: email, password: passwordInput) }
                }

                HStack {
                    Button("Sign in with Email OTP") {
                        otpInput = ""
                        Task { await store.requestOTP(email: email, isNewAccount: false) }
                    }
                    .font(AaharNestTypography.body(13, weight: .semibold))
                    .foregroundColor(AaharNestColors.primaryGreen)

                    Spacer()

                    Button("Forgot password?") {
                        store.authError = nil
                        store.authNotice = nil
                        store.authStep = .forgotPasswordRequest(email: email)
                    }
                    .font(AaharNestTypography.body(13, weight: .medium))
                    .foregroundColor(AaharNestColors.mutedSageText)
                }

                changeEmailButton
            }

        case .otpVerification(let email, let isNewAccount, _):
            VStack(alignment: .leading, spacing: 12) {
                if isNewAccount {
                    styledTextField("Your full name", text: $fullNameInput, keyboard: .default)
                }

                styledTextField("Enter 6-digit OTP code", text: $otpInput, keyboard: .numberPad)

                primaryButton(isNewAccount ? "Verify & Create Account" : "Verify & Sign In") {
                    Task {
                        await store.verifyOTPAndSignIn(
                            email: email,
                            code: otpInput,
                            name: isNewAccount ? fullNameInput : nil
                        )
                    }
                }

                HStack {
                    Button("Resend OTP") {
                        Task { await store.requestOTP(email: email, isNewAccount: isNewAccount) }
                    }
                    .font(AaharNestTypography.body(13, weight: .semibold))
                    .foregroundColor(AaharNestColors.primaryGreen)

                    Spacer()
                    changeEmailButton
                }
            }

        case .forgotPasswordRequest(let initialEmail):
            VStack(alignment: .leading, spacing: 12) {
                styledTextField(
                    "Email address",
                    text: Binding(
                        get: { emailInput.isEmpty ? initialEmail : emailInput },
                        set: { emailInput = $0 }
                    ),
                    keyboard: .emailAddress
                )

                primaryButton("Send Reset Code") {
                    let target = emailInput.isEmpty ? initialEmail : emailInput
                    Task { await store.sendForgotPasswordOTP(email: target) }
                }

                changeEmailButton
            }

        case .forgotPasswordReset(let email, _):
            VStack(alignment: .leading, spacing: 12) {
                styledTextField("Reset OTP code", text: $otpInput, keyboard: .numberPad)

                SecureField("New password (min 8 chars)", text: $newPasswordInput)
                    .padding(13)
                    .background(AaharNestColors.softCream)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                    )

                primaryButton("Update Password") {
                    Task { await store.resetPassword(email: email, code: otpInput, newPassword: newPasswordInput) }
                }

                changeEmailButton
            }
        }
    }

    private var changeEmailButton: some View {
        Button("Use another email") {
            passwordInput = ""
            otpInput = ""
            newPasswordInput = ""
            store.authError = nil
            store.authNotice = nil
            store.authStep = .emailEntry
        }
        .font(AaharNestTypography.body(13, weight: .medium))
        .foregroundColor(AaharNestColors.mutedSageText)
    }

    private func styledTextField(_ placeholder: String, text: Binding<String>, keyboard: UIKeyboardType) -> some View {
        TextField(placeholder, text: text)
            .keyboardType(keyboard)
            .textInputAutocapitalization(keyboard == .emailAddress ? .never : .words)
            .autocorrectionDisabled(keyboard == .emailAddress || keyboard == .numberPad)
            .padding(13)
            .background(AaharNestColors.softCream)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .stroke(AaharNestColors.warmBorder, lineWidth: 1)
            )
    }

    private func primaryButton(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                if store.isAuthBusy {
                    ProgressView()
                        .tint(AaharNestColors.pureWhite)
                } else {
                    Text(title)
                        .font(AaharNestTypography.body(15, weight: .bold))
                }
            }
            .foregroundColor(AaharNestColors.pureWhite)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .background(AaharNestColors.deepForest)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .disabled(store.isAuthBusy)
    }

    private func banner(text: String, isError: Bool) -> some View {
        HStack(alignment: .top, spacing: 8) {
            Image(systemName: isError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                .foregroundColor(isError ? AaharNestColors.dangerRed : AaharNestColors.primaryGreen)
            Text(text)
                .font(AaharNestTypography.body(12.5, weight: .medium))
                .foregroundColor(isError ? AaharNestColors.dangerRed : AaharNestColors.deepForest)
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(isError ? AaharNestColors.dangerSurface : AaharNestColors.sageSurface)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
    }
}
