@preconcurrency import AVFoundation
import KioskCore
import SwiftUI

/// The live picture's widest; on a narrow screen it takes what the buttons leave.
private let livePictureMaxWidth: CGFloat = 320
private let pictureToActionsGap: CGFloat = 16
private let actionGap: CGFloat = 8

/// "Add a person" (Android's `AddPersonDialog`, owner board T1): the short line and the Name
/// field across the top; under them the front camera's live picture at the bottom left
/// (drawn on this screen only) and the buttons stacked at the bottom right, "Cancel" over
/// the main "Take photo" (with a typed name, while nothing runs); under them the consent line
/// (taking the photo is the person's OK), then the try's line ("Looking at the camera..." or
/// what went wrong). A stored person turns the dialog to their card (`PeopleLayer`).
struct AddPersonCard: View {
    let adding: AddPersonState
    let previewSession: AVCaptureSession?
    let onTakePhoto: TapChoice<String>
    let onCancel: TapAction

    @State private var name = ""
    @FocusState private var nameFocused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: feltDialogGap) {
            FeltBodyText(addPersonIntro)
            FeltNameField(text: $name, label: "Name", focused: $nameFocused, enabled: !adding.busy) {
                nameFocused = false
            }
            HStack(alignment: .bottom, spacing: pictureToActionsGap) {
                LiveCameraPicture(session: previewSession)
                    .frame(maxWidth: livePictureMaxWidth)
                VStack(spacing: actionGap) {
                    FeltPillButton(label: cancelLabel, fillsWidth: true, action: onCancel)
                    FeltPillButton(label: takePhotoLabel, emphasized: true, fillsWidth: true, action: takePhoto)
                        .disabled(!adding.canTakePhoto(name: name))
                }
                .fixedSize(horizontal: true, vertical: false)
            }
            FeltFineText(addPersonConsent)
            if adding.busy {
                FeltBodyText(addPersonBusy)
            } else if let problem = adding.problem {
                FeltBodyText(problem.message)
            }
        }
    }

    private var takePhoto: TapAction {
        let typed = name
        let focus = $nameFocused
        let take = onTakePhoto
        return {
            focus.wrappedValue = false
            take(typed)
        }
    }
}

/// An outlined text field on ivory felt (Android's `OutlinedTextField` with
/// `feltTextFieldColors`): the label sits in a notch of the outline; Deep Indigo while
/// editing, muted at rest.
struct FeltNameField: View {
    @Binding var text: String
    let label: String
    var focused: FocusState<Bool>.Binding
    let enabled: Bool
    let onSubmit: () -> Void

    @State private var labelWidth: CGFloat = 0

    var body: some View {
        let editing = focused.wrappedValue
        let ink = enabled && editing ? Palette.feltInk : Palette.feltInkMuted
        TextField("", text: $text)
            .focused(focused)
            .roomFont(RoomType.menuSetting)
            .foregroundStyle(enabled ? Palette.feltInk : Palette.feltInkMuted)
            .tint(Palette.feltInk)
            .textInputAutocapitalization(.words)
            .autocorrectionDisabled()
            .submitLabel(.done)
            .onSubmit(onSubmit)
            .disabled(!enabled)
            .padding(.horizontal, 14)
            .padding(.top, 14)
            .padding(.bottom, 12)
            .frame(maxWidth: .infinity, minHeight: 56, alignment: .leading)
            .overlay {
                NotchedOutline(radius: 6, gapStart: 10, gapWidth: labelWidth + 8)
                    .stroke(ink, lineWidth: editing ? 2 : 1.5)
            }
            .overlay(alignment: .topLeading) {
                Text(label)
                    .roomFont(RoomType.label)
                    .foregroundStyle(ink)
                    .lineLimit(1)
                    .fixedSize()
                    .onGeometryChange(for: CGFloat.self, of: \.size.width) { labelWidth = $0 }
                    .alignmentGuide(.top) { $0.height / 2 }
                    .padding(.leading, 14)
                    .accessibilityHidden(true)
            }
            .accessibilityLabel(label)
    }
}

/// A rounded outline with a gap in its top edge for the field's label.
struct NotchedOutline: Shape {
    let radius: CGFloat
    let gapStart: CGFloat
    let gapWidth: CGFloat

    func path(in rect: CGRect) -> Path {
        let corner = min(radius, rect.height / 2, rect.width / 2)
        let gapEnd = min(rect.minX + gapStart + gapWidth, rect.maxX - corner)
        var path = Path()
        path.move(to: CGPoint(x: gapEnd, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.maxX - corner, y: rect.minY))
        path.addArc(tangent1End: CGPoint(x: rect.maxX, y: rect.minY), tangent2End: CGPoint(x: rect.maxX, y: rect.minY + corner), radius: corner)
        path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - corner))
        path.addArc(tangent1End: CGPoint(x: rect.maxX, y: rect.maxY), tangent2End: CGPoint(x: rect.maxX - corner, y: rect.maxY), radius: corner)
        path.addLine(to: CGPoint(x: rect.minX + corner, y: rect.maxY))
        path.addArc(tangent1End: CGPoint(x: rect.minX, y: rect.maxY), tangent2End: CGPoint(x: rect.minX, y: rect.maxY - corner), radius: corner)
        path.addLine(to: CGPoint(x: rect.minX, y: rect.minY + corner))
        path.addArc(tangent1End: CGPoint(x: rect.minX, y: rect.minY), tangent2End: CGPoint(x: rect.minX + corner, y: rect.minY), radius: corner)
        path.addLine(to: CGPoint(x: rect.minX + gapStart, y: rect.minY))
        return path
    }
}
