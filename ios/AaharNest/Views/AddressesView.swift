import SwiftUI

struct AddressesView: View {
    @ObservedObject var store: StoreViewModel

    @State private var showEditor: Bool = false
    @State private var editingAddress: Address? = nil

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                if store.addresses.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: "mappin.slash")
                            .font(.system(size: 38))
                            .foregroundColor(AaharNestColors.mutedSageText)
                        Text("No saved addresses")
                            .font(AaharNestTypography.editorialHeadline(18, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 48)
                } else {
                    ForEach(store.addresses) { addr in
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(addr.label.uppercased())
                                    .font(.system(size: 10, weight: .bold))
                                    .foregroundColor(AaharNestColors.deepForest)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(AaharNestColors.sageSurface)
                                    .clipShape(Capsule())

                                if addr.isDefault {
                                    Text("DEFAULT")
                                        .font(.system(size: 10, weight: .bold))
                                        .foregroundColor(AaharNestColors.pureWhite)
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 3)
                                        .background(AaharNestColors.primaryGreen)
                                        .clipShape(Capsule())
                                }

                                Spacer()

                                Button("Edit") {
                                    editingAddress = addr
                                    showEditor = true
                                }
                                .font(AaharNestTypography.body(12.5, weight: .semibold))
                                .foregroundColor(AaharNestColors.primaryGreen)
                            }

                            Text(addr.recipientName)
                                .font(AaharNestTypography.body(14.5, weight: .bold))
                                .foregroundColor(AaharNestColors.charcoalText)

                            Text("\(addr.line1), \(addr.city), \(addr.state) – \(addr.pincode)")
                                .font(AaharNestTypography.body(13))
                                .foregroundColor(AaharNestColors.mutedSageText)

                            Text("Phone: \(addr.phone)")
                                .font(AaharNestTypography.body(12.5))
                                .foregroundColor(AaharNestColors.mutedSageText)

                            HStack(spacing: 14) {
                                if !addr.isDefault {
                                    Button("Set as Default") {
                                        store.setDefaultAddress(id: addr.id)
                                    }
                                    .font(AaharNestTypography.body(12.5, weight: .semibold))
                                    .foregroundColor(AaharNestColors.deepForest)
                                }

                                Button("Delete") {
                                    store.deleteAddress(id: addr.id)
                                }
                                .font(AaharNestTypography.body(12.5, weight: .semibold))
                                .foregroundColor(AaharNestColors.dangerRed)
                            }
                            .padding(.top, 4)
                        }
                        .padding(14)
                        .background(AaharNestColors.pureWhite)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .stroke(addr.isDefault ? AaharNestColors.primaryGreen : AaharNestColors.warmBorder, lineWidth: 1)
                        )
                    }
                }
            }
            .padding(16)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Delivery Addresses")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    editingAddress = nil
                    showEditor = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(isPresented: $showEditor) {
            AddressEditorSheet(existing: editingAddress) { saved in
                store.saveAddress(saved)
            }
        }
    }
}

private struct AddressEditorSheet: View {
    @Environment(\.dismiss) private var dismiss

    let existing: Address?
    let onSave: (Address) -> Void

    @State private var label: String = "Home"
    @State private var recipientName: String = ""
    @State private var phone: String = ""
    @State private var line1: String = ""
    @State private var city: String = "Bhubaneswar"
    @State private var stateName: String = "Odisha"
    @State private var pincode: String = ""
    @State private var isDefault: Bool = true

    var body: some View {
        NavigationStack {
            Form {
                Section("Label & Recipient") {
                    TextField("Label (Home / Work)", text: $label)
                    TextField("Recipient Name", text: $recipientName)
                    TextField("Phone Number", text: $phone)
                        .keyboardType(.phonePad)
                }

                Section("Street Address") {
                    TextField("House / Flat / Street", text: $line1)
                    TextField("City", text: $city)
                    TextField("State", text: $stateName)
                    TextField("PIN Code", text: $pincode)
                        .keyboardType(.numberPad)
                    Toggle("Use as default delivery address", isOn: $isDefault)
                }
            }
            .navigationTitle(existing == nil ? "New Address" : "Edit Address")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let next = Address(
                            id: existing?.id ?? "addr_\(UUID().uuidString)",
                            label: label.isEmpty ? "Home" : label,
                            recipientName: recipientName,
                            phone: phone,
                            line1: line1,
                            city: city,
                            state: stateName,
                            pincode: pincode,
                            isDefault: isDefault
                        )
                        onSave(next)
                        dismiss()
                    }
                    .disabled(
                        recipientName.trimmingCharacters(in: .whitespaces).isEmpty ||
                        line1.trimmingCharacters(in: .whitespaces).isEmpty ||
                        pincode.trimmingCharacters(in: .whitespaces).isEmpty
                    )
                }
            }
            .onAppear {
                if let existing {
                    label = existing.label
                    recipientName = existing.recipientName
                    phone = existing.phone
                    line1 = existing.line1
                    city = existing.city
                    stateName = existing.state
                    pincode = existing.pincode
                    isDefault = existing.isDefault
                }
            }
        }
    }
}
