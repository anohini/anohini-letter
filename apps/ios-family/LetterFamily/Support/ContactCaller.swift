import Contacts
import ContactsUI
import FamilyCore
import UIKit

/// "Call" on a notice (Android opens the dialer with no number: the app keeps no phone
/// numbers). iOS has no empty dial pad to open, so the family picks the person and number
/// from their own contacts (the system picker needs no contacts permission and gives the app
/// only the tapped number), and the phone's call prompt follows. Nothing is stored.
@MainActor
final class ContactCaller: NSObject, CNContactPickerDelegate {
    static let shared = ContactCaller()

    func call() {
        guard let presenter = Self.topViewController() else {
            FamilyLog.app.warning("No screen to show the contacts on")
            return
        }
        let picker = CNContactPickerViewController()
        picker.delegate = self
        picker.displayedPropertyKeys = [CNContactPhoneNumbersKey]
        picker.predicateForEnablingContact = NSPredicate(format: "phoneNumbers.@count > 0")
        picker.predicateForSelectionOfProperty = NSPredicate(format: "key == 'phoneNumbers'")
        presenter.present(picker, animated: true)
    }

    nonisolated func contactPicker(_ picker: CNContactPickerViewController, didSelect contactProperty: CNContactProperty) {
        let number = (contactProperty.value as? CNPhoneNumber)?.stringValue
        MainActor.assumeIsolated { Self.dial(number) }
    }

    private static func dial(_ number: String?) {
        guard let number, let link = telURLString(number), let url = URL(string: link) else { return }
        UIApplication.shared.open(url) { opened in
            if !opened { FamilyLog.app.warning("This phone cannot place calls") }
        }
    }

    private static func topViewController() -> UIViewController? {
        let window = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first(where: \.isKeyWindow)
        var top = window?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}
