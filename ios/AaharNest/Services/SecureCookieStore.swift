import Foundation

struct StoredCookie: Codable, Hashable, Sendable {
    let name: String
    let value: String
    let domain: String
    let path: String
    let expiresAt: TimeInterval?
    let isSecure: Bool
    let isHTTPOnly: Bool

    var isExpired: Bool {
        guard let expiresAt else { return false }
        return Date().timeIntervalSince1970 >= expiresAt
    }

    func matches(url: URL, now: Date = Date()) -> Bool {
        if let expiresAt, now.timeIntervalSince1970 >= expiresAt {
            return false
        }
        guard let host = url.host?.lowercased() else { return false }
        let normalizedDomain = domain.lowercased().trimmingCharacters(in: CharacterSet(charactersIn: "."))
        let hostMatches = host == normalizedDomain || host.hasSuffix(".\(normalizedDomain)")
        guard hostMatches else { return false }

        let requestPath = url.path.isEmpty ? "/" : url.path
        let cookiePath = path.isEmpty ? "/" : path
        let pathMatches = requestPath.hasPrefix(cookiePath)
        guard pathMatches else { return false }

        if isSecure && url.scheme?.lowercased() != "https" {
            return false
        }
        return true
    }

    var key: String {
        "\(name)|\(domain.lowercased())|\(path)"
    }
}

final class SecureCookieStore: @unchecked Sendable {
    private let keychain: KeychainStoring
    private let account: String
    private let lock = NSLock()
    private var cookies: [StoredCookie]

    init(
        keychain: KeychainStoring = KeychainService.shared,
        account: String = "aaharnest_cookies_v1"
    ) {
        self.keychain = keychain
        self.account = account
        if let data = try? keychain.loadData(account: account),
           let decoded = try? JSONDecoder().decode([StoredCookie].self, from: data) {
            self.cookies = decoded.filter { !$0.isExpired }
        } else {
            self.cookies = []
        }
    }

    func storeCookies(from response: HTTPURLResponse, for url: URL) {
        var headerFields: [String: String] = [:]
        for (k, v) in response.allHeaderFields {
            if let ks = k as? String, let vs = v as? String {
                headerFields[ks] = vs
            }
        }
        let parsed = HTTPCookie.cookies(withResponseHeaderFields: headerFields, for: url)
        guard !parsed.isEmpty else { return }

        lock.lock()
        defer { lock.unlock() }

        let fallbackExpiry = Date().addingTimeInterval(30 * 24 * 60 * 60).timeIntervalSince1970
        for httpCookie in parsed {
            let expiry = httpCookie.expiresDate?.timeIntervalSince1970 ?? fallbackExpiry
            let stored = StoredCookie(
                name: httpCookie.name,
                value: httpCookie.value,
                domain: httpCookie.domain,
                path: httpCookie.path,
                expiresAt: expiry,
                isSecure: httpCookie.isSecure,
                isHTTPOnly: httpCookie.isHTTPOnly
            )
            cookies.removeAll { $0.key == stored.key }
            if !stored.value.isEmpty && !stored.isExpired {
                cookies.append(stored)
            }
        }
        persistLocked()
    }

    func cookieHeader(for url: URL, now: Date = Date()) -> String? {
        lock.lock()
        defer { lock.unlock() }

        pruneExpiredLocked(now: now)
        let matching = cookies.filter { $0.matches(url: url, now: now) }
        guard !matching.isEmpty else { return nil }
        return matching.map { "\($0.name)=\($0.value)" }.joined(separator: "; ")
    }

    func csrfToken(for url: URL, now: Date = Date()) -> String? {
        lock.lock()
        defer { lock.unlock() }

        pruneExpiredLocked(now: now)
        return cookies.first { $0.name == "an_csrf" && $0.matches(url: url, now: now) }?.value
    }

    func clearAll() {
        lock.lock()
        defer { lock.unlock() }

        cookies.removeAll()
        try? keychain.deleteData(account: account)
    }

    func allValidCookies(now: Date = Date()) -> [StoredCookie] {
        lock.lock()
        defer { lock.unlock() }

        pruneExpiredLocked(now: now)
        return cookies
    }

    private func pruneExpiredLocked(now: Date) {
        let countBefore = cookies.count
        cookies.removeAll { cookie in
            guard let expiresAt = cookie.expiresAt else { return false }
            return now.timeIntervalSince1970 >= expiresAt
        }
        if cookies.count != countBefore {
            persistLocked()
        }
    }

    private func persistLocked() {
        if cookies.isEmpty {
            try? keychain.deleteData(account: account)
            return
        }
        if let data = try? JSONEncoder().encode(cookies) {
            try? keychain.saveData(data, account: account)
        }
    }
}
