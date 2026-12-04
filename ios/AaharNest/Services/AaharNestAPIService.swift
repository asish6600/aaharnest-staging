import Foundation

struct APIHealthResponse: Decodable, Sendable {
    let status: String
    let env: String?
    let mongo: Bool?
}

struct APICsrfResponse: Decodable, Sendable {
    let ok: Bool
}

struct APIAuthCheckResponse: Decodable, Sendable {
    let exists: Bool
    let hasPassword: Bool

    enum CodingKeys: String, CodingKey {
        case exists
        case hasPassword = "has_password"
    }
}

struct APIBasicResponse: Decodable, Sendable {
    let ok: Bool?
    let message: String?
    let detail: String?
}

struct APIUserDTO: Decodable, Sendable {
    let id: String
    let email: String
    let displayName: String?
    let name: String?
    let mobile: String?
    let city: String?
    let role: String?
    let emailVerified: Bool?
    let mobileVerified: Bool?

    enum CodingKeys: String, CodingKey {
        case id
        case email
        case displayName = "display_name"
        case name
        case mobile
        case city
        case role
        case emailVerified = "email_verified"
        case mobileVerified = "mobile_verified"
    }

    func toAuthSession(
        fallbackEmail: String = "",
        environment: APIEnvironment = .development,
        customBaseURL: String = AppConfig.developmentBaseURL
    ) -> AuthSession {
        let resolvedName: String
        if let dn = displayName, !dn.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            resolvedName = dn
        } else if let n = name, !n.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            resolvedName = n
        } else {
            let mail = email.isEmpty ? fallbackEmail : email
            resolvedName = mail.split(separator: "@").first.map(String.init) ?? "AaharNest Customer"
        }
        return AuthSession(
            isSignedIn: true,
            email: email.isEmpty ? fallbackEmail : email,
            displayName: resolvedName,
            mobile: mobile ?? "",
            city: (city?.isEmpty == false) ? (city ?? "Bhubaneswar, Odisha") : "Bhubaneswar, Odisha",
            role: UserRole(raw: role ?? "customer"),
            environment: environment,
            customBaseURL: customBaseURL
        )
    }
}

struct APIUserEnvelope: Decodable, Sendable {
    let user: APIUserDTO?
    let ok: Bool?
    let message: String?
}

private struct APIEmailPayload: Encodable {
    let email: String
}

private struct APILoginPayload: Encodable {
    let email: String
    let password: String
}

private struct APIOTPVerifyPayload: Encodable {
    let email: String
    let code: String
    let name: String?
}

private struct APIPasswordResetPayload: Encodable {
    let email: String
    let code: String
    let newPassword: String

    enum CodingKeys: String, CodingKey {
        case email
        case code
        case newPassword = "new_password"
    }
}

enum AaharNestAPIError: LocalizedError, Equatable {
    case invalidURL
    case networkFailure(String)
    case httpError(statusCode: Int, message: String)
    case decodingError(String)

    var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "The configured API URL is invalid."
        case .networkFailure(let message):
            return message
        case .httpError(_, let message):
            return message
        case .decodingError(let message):
            return message
        }
    }
}

enum APIErrorParser {
    static func extractMessage(from data: Data, statusCode: Int) -> String {
        guard !data.isEmpty,
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return defaultMessage(for: statusCode)
        }

        if let detailString = json["detail"] as? String,
           !detailString.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return detailString
        }

        if let detailArray = json["detail"] as? [[String: Any]], !detailArray.isEmpty {
            let messages = detailArray.compactMap { item -> String? in
                guard let msg = item["msg"] as? String, !msg.isEmpty else { return nil }
                return msg
            }
            if !messages.isEmpty {
                return messages.joined(separator: "\n")
            }
        }

        if let message = json["message"] as? String,
           !message.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return message
        }

        return defaultMessage(for: statusCode)
    }

    private static func defaultMessage(for statusCode: Int) -> String {
        switch statusCode {
        case 401:
            return "Please sign in to continue."
        case 403:
            return "Security verification failed. Please try again."
        case 429:
            return "Too many attempts. Please wait a moment and try again."
        case 500...599:
            return "Server is temporarily unavailable. Please try again."
        default:
            return "Request failed (HTTP \(statusCode))."
        }
    }
}

protocol URLTransport: Sendable {
    func data(for request: URLRequest) async throws -> (Data, URLResponse)
}

extension URLSession: URLTransport {}

final class AaharNestAPIService: @unchecked Sendable {
    private let cookieStore: SecureCookieStore
    private let transport: URLTransport
    private let lock = NSLock()
    private var baseURL: URL

    init(
        baseURLString: String = AppConfig.developmentBaseURL,
        cookieStore: SecureCookieStore = SecureCookieStore(),
        transport: URLTransport? = nil
    ) {
        self.cookieStore = cookieStore
        self.baseURL = AppConfig.normalizedBaseURL(from: baseURLString)
            ?? URL(string: "\(AppConfig.developmentBaseURL)/")!
        if let transport {
            self.transport = transport
        } else {
            let config = URLSessionConfiguration.ephemeral
            config.timeoutIntervalForRequest = 20
            config.timeoutIntervalForResource = 30
            config.httpShouldSetCookies = false
            config.httpCookieAcceptPolicy = .never
            config.httpCookieStorage = nil
            self.transport = URLSession(configuration: config)
        }
    }

    func currentBaseURL() -> URL {
        lock.lock()
        defer { lock.unlock() }
        return baseURL
    }

    func updateBaseURL(_ raw: String) -> Bool {
        guard let normalized = AppConfig.normalizedBaseURL(from: raw) else {
            return false
        }
        lock.lock()
        defer { lock.unlock() }
        self.baseURL = normalized
        return true
    }

    // MARK: - Endpoints

    func healthCheck() async throws -> APIHealthResponse {
        try await send(path: "api/health", method: "GET", body: Optional<APIEmailPayload>.none)
    }

    func refreshCsrf() async throws {
        let _: APICsrfResponse = try await send(path: "api/csrf", method: "GET", body: Optional<APIEmailPayload>.none)
    }

    func checkEmail(_ email: String) async throws -> APIAuthCheckResponse {
        try await send(
            path: "api/auth/check",
            method: "POST",
            body: APIEmailPayload(email: email.trimmingCharacters(in: .whitespacesAndNewlines))
        )
    }

    func requestOTP(email: String) async throws -> APIBasicResponse {
        try await send(
            path: "api/auth/otp/request",
            method: "POST",
            body: APIEmailPayload(email: email.trimmingCharacters(in: .whitespacesAndNewlines))
        )
    }

    func verifyOTP(email: String, code: String, name: String?) async throws -> AuthSession {
        let trimmedName = name?.trimmingCharacters(in: .whitespacesAndNewlines)
        let payload = APIOTPVerifyPayload(
            email: email.trimmingCharacters(in: .whitespacesAndNewlines),
            code: code.trimmingCharacters(in: .whitespacesAndNewlines),
            name: (trimmedName?.isEmpty == false) ? trimmedName : nil
        )
        let envelope: APIUserEnvelope = try await send(path: "api/auth/otp/verify", method: "POST", body: payload)
        guard let user = envelope.user else {
            throw AaharNestAPIError.decodingError("Invalid response from server: missing user profile.")
        }
        return user.toAuthSession(fallbackEmail: email)
    }

    func login(email: String, password: String) async throws -> AuthSession {
        let payload = APILoginPayload(
            email: email.trimmingCharacters(in: .whitespacesAndNewlines),
            password: password
        )
        let envelope: APIUserEnvelope = try await send(path: "api/auth/login", method: "POST", body: payload)
        guard let user = envelope.user else {
            throw AaharNestAPIError.decodingError("Invalid response from server: missing user profile.")
        }
        return user.toAuthSession(fallbackEmail: email)
    }

    func fetchCurrentUser() async throws -> AuthSession? {
        do {
            let envelope: APIUserEnvelope = try await send(
                path: "api/auth/me",
                method: "GET",
                body: Optional<APIEmailPayload>.none
            )
            return envelope.user?.toAuthSession()
        } catch let error as AaharNestAPIError {
            if case .httpError(let statusCode, _) = error, statusCode == 401 {
                return nil
            }
            throw error
        }
    }

    func logout() async throws {
        defer { cookieStore.clearAll() }
        let _: APIBasicResponse = try await send(
            path: "api/auth/logout",
            method: "POST",
            body: Optional<APIEmailPayload>.none
        )
    }

    func logoutAll() async throws {
        defer { cookieStore.clearAll() }
        let _: APIBasicResponse = try await send(
            path: "api/auth/logout-all",
            method: "POST",
            body: Optional<APIEmailPayload>.none
        )
    }

    func forgotPassword(email: String) async throws -> APIBasicResponse {
        try await send(
            path: "api/auth/password/forgot",
            method: "POST",
            body: APIEmailPayload(email: email.trimmingCharacters(in: .whitespacesAndNewlines))
        )
    }

    func resetPassword(email: String, code: String, newPassword: String) async throws -> APIBasicResponse {
        let payload = APIPasswordResetPayload(
            email: email.trimmingCharacters(in: .whitespacesAndNewlines),
            code: code.trimmingCharacters(in: .whitespacesAndNewlines),
            newPassword: newPassword
        )
        return try await send(path: "api/auth/password/reset", method: "POST", body: payload)
    }

    // MARK: - Request Execution + Double-Submit CSRF

    private func send<RequestBody: Encodable, ResponseBody: Decodable>(
        path: String,
        method: String,
        body: RequestBody?,
        didRetryCsrf: Bool = false
    ) async throws -> ResponseBody {
        let rootURL = currentBaseURL()
        let url = rootURL.appendingPathComponent(path)

        let isMutating = ["POST", "PUT", "PATCH", "DELETE"].contains(method.uppercased())
        if isMutating && cookieStore.csrfToken(for: url) == nil {
            try await fetchAndStoreCsrf(relativeTo: rootURL)
        }

        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        if let cookieHeader = cookieStore.cookieHeader(for: url) {
            request.setValue(cookieHeader, forHTTPHeaderField: "Cookie")
        }

        if isMutating, let csrfToken = cookieStore.csrfToken(for: url) {
            request.setValue(csrfToken, forHTTPHeaderField: "X-CSRF-Token")
        }

        if let body {
            request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONEncoder().encode(body)
        } else if isMutating {
            request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        }

        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await transport.data(for: request)
        } catch {
            throw AaharNestAPIError.networkFailure("Unable to connect to AaharNest server. Please check your connection.")
        }

        guard let httpResponse = response as? HTTPURLResponse else {
            throw AaharNestAPIError.networkFailure("Invalid server response.")
        }

        cookieStore.storeCookies(from: httpResponse, for: url)

        if httpResponse.statusCode == 403 && isMutating && !didRetryCsrf {
            try await fetchAndStoreCsrf(relativeTo: rootURL)
            return try await send(path: path, method: method, body: body, didRetryCsrf: true)
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            let message = APIErrorParser.extractMessage(from: data, statusCode: httpResponse.statusCode)
            throw AaharNestAPIError.httpError(statusCode: httpResponse.statusCode, message: message)
        }

        do {
            return try JSONDecoder().decode(ResponseBody.self, from: data)
        } catch {
            throw AaharNestAPIError.decodingError("Failed to parse server response.")
        }
    }

    private func fetchAndStoreCsrf(relativeTo rootURL: URL) async throws {
        let csrfURL = rootURL.appendingPathComponent("api/csrf")
        var request = URLRequest(url: csrfURL)
        request.httpMethod = "GET"
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let cookieHeader = cookieStore.cookieHeader(for: csrfURL) {
            request.setValue(cookieHeader, forHTTPHeaderField: "Cookie")
        }
        let (_, response) = try await transport.data(for: request)
        if let httpResponse = response as? HTTPURLResponse {
            cookieStore.storeCookies(from: httpResponse, for: csrfURL)
        }
    }
}
