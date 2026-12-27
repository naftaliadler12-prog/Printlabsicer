import ManagedSettings
import ManagedSettingsUI
import UIKit

/// The clean "temporarily locked" screen shown in place of a shielded app.
/// iOS doesn't allow a live ticking timer here, so it shows the unlock time instead.
class ShieldConfigurationExtension: ShieldConfigurationDataSource {

    override func configuration(shielding application: Application) -> ShieldConfiguration {
        make(name: application.localizedDisplayName)
    }
    override func configuration(shielding application: Application, in category: ActivityCategory) -> ShieldConfiguration {
        make(name: application.localizedDisplayName)
    }
    override func configuration(shielding webDomain: WebDomain) -> ShieldConfiguration {
        make(name: webDomain.domain)
    }
    override func configuration(shielding webDomain: WebDomain, in category: ActivityCategory) -> ShieldConfiguration {
        make(name: webDomain.domain)
    }

    private func make(name: String?) -> ShieldConfiguration {
        var subtitle = "You're in a focus session. It unlocks automatically."
        if let end = SessionStore.active?.endsAt {
            let f = DateFormatter(); f.timeStyle = .short; f.dateStyle = .none
            subtitle = "You're in a focus session. It unlocks automatically at \(f.string(from: end))."
        }
        let blue = UIColor(red: 0.18, green: 0.42, blue: 1.0, alpha: 1)
        return ShieldConfiguration(
            backgroundBlurStyle: .systemChromeMaterialDark,
            backgroundColor: UIColor(red: 0.03, green: 0.05, blue: 0.12, alpha: 0.96),
            icon: UIImage(systemName: "lock.fill"),
            title: ShieldConfiguration.Label(text: "\(name ?? "This app") is locked", color: .white),
            subtitle: ShieldConfiguration.Label(text: subtitle, color: UIColor(white: 1, alpha: 0.7)),
            primaryButtonLabel: ShieldConfiguration.Label(text: "Back to focus", color: .white),
            primaryButtonBackgroundColor: blue
        )
    }
}
