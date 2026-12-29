import Foundation

/// The contract that lets a Mac app and an Android app decide whether they can talk.
public enum Compatibility {
    public static let protocolVersion = 1
    public static let minMacAppVersion = "0.3.0"
    public static let minAndroidAppVersion = "0.3.0"

    public enum Verdict: Equatable, Sendable {
        case compatible
        case protocolUnsupported(peer: Int?)
        case peerTooOld(peerVersion: String?, minimum: String)
    }

    public static var currentAppVersion: String {
        (Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String) ?? "0.0.0"
    }

    public static func minimumVersion(for platform: String?) -> String {
        platform == "macos" ? minMacAppVersion : minAndroidAppVersion
    }

    public static func checkPeer(platform: String?, appVersion: String?, proto: Int?) -> Verdict {
        guard let proto, proto >= protocolVersion else {
            return .protocolUnsupported(peer: proto)
        }
        let minimum = minimumVersion(for: platform)
        guard let peer = parse(appVersion), let min = parse(minimum), peer >= min else {
            return .peerTooOld(peerVersion: appVersion, minimum: minimum)
        }
        return .compatible
    }

    private struct Version: Comparable {
        let major: Int
        let minor: Int
        let patch: Int

        static func < (lhs: Version, rhs: Version) -> Bool {
            (lhs.major, lhs.minor, lhs.patch) < (rhs.major, rhs.minor, rhs.patch)
        }
    }

    private static func parse(_ version: String?) -> Version? {
        guard let version else { return nil }
        let parts = version.split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count == 3,
              let major = Int(parts[0]),
              let minor = Int(parts[1]),
              let patch = Int(parts[2]) else {
            return nil
        }
        return Version(major: major, minor: minor, patch: patch)
    }
}
