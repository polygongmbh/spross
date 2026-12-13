import SwiftUI
import SprossKern

extension View {
    /// Springs or shakes the view once as `motion` turns to `.pop` or `.shake` (kern's `VerdictMotion`);
    /// still with the system's animations off.
    func verdictMotion(_ motion: VerdictMotion) -> some View {
        modifier(VerdictMotionEffect(motion: motion))
    }
}

private struct VerdictMotionEffect: ViewModifier {
    let motion: VerdictMotion
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private struct Pose {
        var scale = 1.0
        var offset = 0.0
    }

    func body(content: Content) -> some View {
        content.keyframeAnimator(initialValue: Pose(), trigger: reduceMotion ? .none : motion) { view, pose in
            view.scaleEffect(pose.scale).offset(x: pose.offset)
        } keyframes: { _ in
            // why: a track takes no `if`; a motion it is not runs flat, and the trigger alone holds still under Reduce Motion.
            let pop = motion == .pop ? 1.0 : 0.0
            let shake = motion == .shake ? 1.0 : 0.0
            KeyframeTrack(\.scale) {
                SpringKeyframe(1 + 0.08 * pop, duration: 0.12)
                SpringKeyframe(1.0, duration: 0.3)
            }
            KeyframeTrack(\.offset) {
                CubicKeyframe(-8 * shake, duration: 0.06)
                CubicKeyframe(8 * shake, duration: 0.08)
                CubicKeyframe(-5 * shake, duration: 0.08)
                CubicKeyframe(0, duration: 0.06)
            }
        }
    }
}
