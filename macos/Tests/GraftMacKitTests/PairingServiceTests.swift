import Foundation
import XCTest
@testable import GraftMacKit
@testable import GraftProtocol

final class PairingServiceTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_762_752_000)
    private let phone = "phone-fingerprint"
    private let stranger = "stranger-fingerprint"

    private func service(paired: Set<String> = [], appVersion: String = "0.3.0") throws -> PairingService {
        let identity = try DeviceIdentity.loadOrCreate(tag: "kr.jjw.graft.test.pairing.\(UUID().uuidString)")
        return PairingService(local: identity, paired: paired, appVersion: appVersion)
    }

    private func helloEnvelope(
        appVersion: String? = "0.3.0",
        proto: Int? = 1,
        platform: String? = "android"
    ) -> Envelope {
        var payload: [String: JSONValue] = [:]
        if let appVersion { payload["appVersion"] = .string(appVersion) }
        if let proto { payload["proto"] = .number(Double(proto)) }
        if let platform { payload["platform"] = .string(platform) }
        return Envelope(type: "hello", payload: .object(payload))
    }

    func testUnpairedPeerCannotSendHello() throws {
        let service = try service()

        let outcome = service.handle(
            envelope: Envelope(type: "hello", payload: .object([:])),
            peerFingerprint: stranger,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "error")
        XCTAssertEqual(outcome.replies.first?.payload.objectValue?["code"]?.stringValue, "unpaired")
        XCTAssertTrue(outcome.close, "an unpaired peer must be disconnected")
    }

    func testUnpairedPeerCannotPing() throws {
        let service = try service()

        let outcome = service.handle(
            envelope: Envelope(type: "ping", payload: .object([:])),
            peerFingerprint: stranger,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "error")
        XCTAssertTrue(outcome.close)
    }

    func testPairedPeerGetsHelloOk() throws {
        let service = try service(paired: [phone])

        let outcome = service.handle(
            envelope: helloEnvelope(),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "hello.ok")
        XCTAssertEqual(outcome.replies.first?.payload.objectValue?["appVersion"]?.stringValue, "0.3.0")
        XCTAssertFalse(outcome.close)
    }

    func testOldPhoneHelloIsRejected() throws {
        let service = try service(paired: [phone])

        let outcome = service.handle(
            envelope: helloEnvelope(appVersion: "0.2.9"),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "error")
        XCTAssertEqual(outcome.replies.first?.payload.objectValue?["code"]?.stringValue, "app_unsupported")
        XCTAssertTrue(outcome.close)
        XCTAssertEqual(service.takeHandshakeError(), "Update Graft on your phone to 0.3.0 or later.")
        XCTAssertNil(service.takeHandshakeError())
    }

    func testHelloWithoutAppVersionIsRejected() throws {
        let service = try service(paired: [phone])

        let outcome = service.handle(
            envelope: helloEnvelope(appVersion: nil),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.payload.objectValue?["code"]?.stringValue, "app_unsupported")
        XCTAssertTrue(outcome.close)
    }

    func testHelloWithUnsupportedProtocolIsRejected() throws {
        let service = try service(paired: [phone])

        let outcome = service.handle(
            envelope: helloEnvelope(proto: 0),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.payload.objectValue?["code"]?.stringValue, "proto_unsupported")
        XCTAssertTrue(outcome.close)
    }

    func testPairedPeerGetsPong() throws {
        let service = try service(paired: [phone])

        let outcome = service.handle(
            envelope: Envelope(type: "ping", payload: .object([:])),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "pong")
        XCTAssertFalse(outcome.close)
    }

    func testPairingStoresTheAuthenticatedFingerprint() throws {
        let service = try service()
        let issued = service.beginPairing(now: now, host: "127.0.0.1", port: 47800, deviceName: "Mac")

        let outcome = service.handle(
            envelope: Envelope(
                type: "pair.request",
                payload: .object([
                    "token": .string(issued.token),
                    "deviceId": .string("android-1"),
                    "name": .string("Phone"),
                    "platform": .string("android")
                ])
            ),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "pair.ok")
        XCTAssertTrue(service.allowedFingerprints.contains(phone))
        XCTAssertFalse(service.isPairingOpen(now: now), "a consumed token closes the window")
    }

    func testReplayingPairRequestOnTheSameConnectionIsRejected() throws {
        let service = try service()
        let issued = service.beginPairing(now: now, host: "127.0.0.1", port: 47800, deviceName: "Mac")
        let request = Envelope(
            type: "pair.request",
            payload: .object([
                "token": .string(issued.token),
                "deviceId": .string("android-1"),
                "name": .string("Phone"),
                "platform": .string("android")
            ])
        )

        let first = service.handle(envelope: request, peerFingerprint: phone, now: now)
        XCTAssertEqual(first.replies.first?.type, "pair.ok")

        let second = service.handle(envelope: request, peerFingerprint: phone, now: now)
        XCTAssertEqual(second.replies.first?.type, "error")
        XCTAssertTrue(second.close, "a replayed pair.request must close the connection")
    }

    func testExpiredTokenIsRejected() throws {
        let service = try service()
        let issued = service.beginPairing(now: now, host: "127.0.0.1", port: 47800, deviceName: "Mac")

        let outcome = service.handle(
            envelope: Envelope(
                type: "pair.request",
                payload: .object(["token": .string(issued.token)])
            ),
            peerFingerprint: phone,
            now: now.addingTimeInterval(121)
        )

        XCTAssertEqual(outcome.replies.first?.type, "error")
        XCTAssertFalse(service.allowedFingerprints.contains(phone))
    }

    func testLastPairedPeerCarriesTheNameFromThePayload() throws {
        let service = try service()
        XCTAssertNil(service.lastPairedPeer, "nothing paired yet")

        let issued = service.beginPairing(now: now, host: "127.0.0.1", port: 47800, deviceName: "Mac")
        _ = service.handle(
            envelope: Envelope(
                type: "pair.request",
                payload: .object([
                    "token": .string(issued.token),
                    "deviceId": .string("android-1"),
                    "name": .string("Galaxy S24"),
                    "platform": .string("android")
                ])
            ),
            peerFingerprint: phone,
            now: now
        )

        XCTAssertEqual(service.lastPairedPeer?.fingerprint, phone)
        XCTAssertEqual(service.lastPairedPeer?.name, "Galaxy S24")
    }

    func testFingerprintFromAnotherPeerIsNeverAccepted() throws {
        let service = try service(paired: [phone])

        let outcome = service.handle(
            envelope: Envelope(type: "clipboard.update", payload: .object([:])),
            peerFingerprint: stranger,
            now: now
        )

        XCTAssertEqual(outcome.replies.first?.type, "error")
        XCTAssertTrue(outcome.close)
    }
}
