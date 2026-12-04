import SwiftUI

struct AccountView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    @State private var showEnvironmentSheet: Bool = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                profileHeaderCard

                if let banner = store.serverStatusBanner {
                    Text(banner)
                        .font(AaharNestTypography.body(12.5, weight: .medium))
                        .foregroundColor(AaharNestColors.deepForest)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(AaharNestColors.sageSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }

                VStack(spacing: 1) {
                    accountRow(icon: "bag.fill", title: "My Orders", subtitle: "\(store.orders.count) placed order(s)") {
                        navigate(.orders)
                    }
                    Divider()
                    accountRow(icon: "heart.fill", title: "Saved Wishlist", subtitle: "\(store.wishlistSlugs.count) item(s)") {
                        navigate(.wishlist)
                    }
                    Divider()
                    accountRow(icon: "mappin.and.ellipse", title: "Delivery Addresses", subtitle: "\(store.addresses.count) saved address(es)") {
                        navigate(.addresses)
                    }
                    Divider()
                    accountRow(icon: "server.rack", title: "API Environment", subtitle: "\(store.session.environment.label) • \(store.session.resolvedBaseURLString)") {
                        showEnvironmentSheet = true
                    }
                }
                .background(AaharNestColors.pureWhite)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                )

                VStack(spacing: 10) {
                    Button {
                        Task { await store.refreshSessionFromServer() }
                    } label: {
                        HStack {
                            if store.isCheckingServer {
                                ProgressView()
                            } else {
                                Image(systemName: "arrow.clockwise")
                            }
                            Text("Verify Backend & Session")
                        }
                        .font(AaharNestTypography.body(14, weight: .semibold))
                        .foregroundColor(AaharNestColors.deepForest)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(AaharNestColors.pureWhite)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                        )
                    }

                    if store.session.isSignedIn {
                        Button {
                            Task { await store.signOut(allDevices: false) }
                        } label: {
                            Text("Sign Out")
                                .font(AaharNestTypography.body(14, weight: .bold))
                                .foregroundColor(AaharNestColors.dangerRed)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(AaharNestColors.dangerSurface)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }

                        Button {
                            Task { await store.signOut(allDevices: true) }
                        } label: {
                            Text("Sign Out From All Devices")
                                .font(AaharNestTypography.body(13, weight: .semibold))
                                .foregroundColor(AaharNestColors.mutedSageText)
                                .padding(.vertical, 6)
                        }
                    } else {
                        Button {
                            store.openSignIn()
                        } label: {
                            Text("Sign In / Create Account")
                                .font(AaharNestTypography.body(15, weight: .bold))
                                .foregroundColor(AaharNestColors.pureWhite)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 13)
                                .background(AaharNestColors.deepForest)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                        .accessibilityIdentifier("account_sign_in_button")
                    }
                }
            }
            .padding(16)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Account")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showEnvironmentSheet) {
            EnvironmentConfigSheet(store: store)
        }
    }

    private var profileHeaderCard: some View {
        HStack(spacing: 14) {
            AaharNestLogoMark(size: 52)
            VStack(alignment: .leading, spacing: 3) {
                Text(store.session.isSignedIn ? store.session.displayName : "Guest Browser")
                    .font(AaharNestTypography.editorialHeadline(19, weight: .bold))
                    .foregroundColor(AaharNestColors.deepForest)
                    .accessibilityIdentifier("account_profile_name")
                Text(store.session.isSignedIn ? store.session.email : "Sign in to sync your verified session")
                    .font(AaharNestTypography.body(13))
                    .foregroundColor(AaharNestColors.mutedSageText)
                if store.session.isSignedIn {
                    Text(store.session.role == .admin ? "Admin Account" : "Verified Member")
                        .font(.system(size: 10.5, weight: .bold))
                        .foregroundColor(AaharNestColors.primaryGreen)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 2)
                        .background(AaharNestColors.sageSurface)
                        .clipShape(Capsule())
                }
            }
            Spacer()
        }
        .padding(16)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
        )
    }

    private func accountRow(icon: String, title: String, subtitle: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.system(size: 16))
                    .foregroundColor(AaharNestColors.primaryGreen)
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(AaharNestTypography.body(14.5, weight: .semibold))
                        .foregroundColor(AaharNestColors.charcoalText)
                    Text(subtitle)
                        .font(AaharNestTypography.body(12))
                        .foregroundColor(AaharNestColors.mutedSageText)
                        .lineLimit(1)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundColor(AaharNestColors.mutedSageText)
            }
            .padding(14)
        }
        .buttonStyle(.plain)
    }
}

struct EnvironmentConfigSheet: View {
    @ObservedObject var store: StoreViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var selectedEnv: APIEnvironment = .development
    @State private var customURL: String = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Backend Environment") {
                    Picker("Environment", selection: $selectedEnv) {
                        ForEach(APIEnvironment.allCases) { env in
                            Text(env.label).tag(env)
                        }
                    }
                    .pickerStyle(.inline)
                }

                if selectedEnv == .custom {
                    Section("Custom API Base URL") {
                        TextField("https://api.aaharnest.com/", text: $customURL)
                            .keyboardType(.URL)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                    }
                } else {
                    Section("Resolved Endpoint") {
                        Text(selectedEnv.defaultBaseURLString)
                            .font(AaharNestTypography.body(13))
                            .foregroundColor(AaharNestColors.mutedSageText)
                    }
                }
            }
            .navigationTitle("API Configuration")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Apply") {
                        let targetURL = customURL
                        let targetEnv = selectedEnv
                        Task {
                            await store.configureEnvironment(targetEnv, customURL: targetURL)
                            dismiss()
                        }
                    }
                }
            }
            .onAppear {
                selectedEnv = store.session.environment
                customURL = store.session.customBaseURL
            }
        }
    }
}
