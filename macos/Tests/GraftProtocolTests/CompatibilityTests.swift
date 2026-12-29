import XCTest
@testable import GraftProtocol

final class CompatibilityTests: XCTestCase {
    func testMinimumVersionsAreDefined() {
        XCTAssertEqual(Compatibility.protocolVersion, 1)
        XCTAssertEqual(Compatibility.minMacAppVersion, "0.3.0")
        XCTAssertEqual(Compatibility.minAndroidAppVersion, "0.3.0")
    }

    func testMinimumVersionIsCompatible() {
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.3.0", proto: 1),
            .compatible
        )
    }

    func testNewerPeerStaysCompatible() {
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.3.1", proto: 1),
            .compatible
        )
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "1.0.0", proto: 1),
            .compatible
        )
    }

    func testOlderPhoneIsRejectedWithMinimumVersion() {
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.2.9", proto: 1),
            .peerTooOld(peerVersion: "0.2.9", minimum: "0.3.0")
        )
    }

    func testMacPlatformUsesMacMinimum() {
        XCTAssertEqual(Compatibility.minimumVersion(for: "macos"), "0.3.0")
        XCTAssertEqual(Compatibility.minimumVersion(for: "android"), "0.3.0")
        XCTAssertEqual(Compatibility.minimumVersion(for: nil), "0.3.0")
    }

    func testMissingOrMalformedVersionIsRejected() {
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: nil, proto: 1),
            .peerTooOld(peerVersion: nil, minimum: "0.3.0")
        )
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.3", proto: 1),
            .peerTooOld(peerVersion: "0.3", minimum: "0.3.0")
        )
    }

    func testLowerOrMissingProtocolIsRejected() {
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.3.0", proto: 0),
            .protocolUnsupported(peer: 0)
        )
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.3.0", proto: nil),
            .protocolUnsupported(peer: nil)
        )
    }

    func testNewerProtocolStillSpeaksV1() {
        XCTAssertEqual(
            Compatibility.checkPeer(platform: "android", appVersion: "0.3.0", proto: 2),
            .compatible
        )
    }
}
