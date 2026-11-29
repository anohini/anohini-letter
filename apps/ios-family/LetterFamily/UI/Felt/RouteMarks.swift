import FamilyCore
import SwiftUI

/// The embroidered route patch (a merrowed name tape): gold "ON DEVICE" or silver "ON CLOUD",
/// `width` wide at the art's 640 x 220 aspect, with a soft drop shadow under the badge only.
/// The family app shows one on every letter (72 pt). VoiceOver: where it was written.
struct RoutePatch: View {
    let source: CaptionSource
    var width: CGFloat = CGFloat(notePatchWidth)

    var body: some View {
        Group {
            if let image = AndroidAsset.image(source.patchImageName) {
                Image(uiImage: image)
                    .resizable()
                    .interpolation(.medium)
                    .feltShadow(elevation: CGFloat(routePatchElevation(width: Double(width))))
            } else {
                Capsule().fill(Palette.thread(source))
            }
        }
        .frame(width: width, height: width * CGFloat(patchSourceHeight / patchSourceWidth))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(source.spokenRoute)
    }
}
