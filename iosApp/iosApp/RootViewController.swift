import ChaliceKit
import UIKit

/// Hosts the shared Compose UI full screen and turns the screen the way the current game is laid out.
class RootViewController: UIViewController {
    private var landscape = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(named: "Background")

        let content = MainViewControllerKt.MainViewController(onLandscapeChange: { [weak self] landscape in
            self?.turn(landscape: landscape.boolValue)
        })
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
    }

    private func turn(landscape: Bool) {
        guard landscape != self.landscape else { return }
        self.landscape = landscape
        setNeedsUpdateOfSupportedInterfaceOrientations()
        view.window?.windowScene?.requestGeometryUpdate(.iOS(interfaceOrientations: supportedInterfaceOrientations))
    }

    override var supportedInterfaceOrientations: UIInterfaceOrientationMask {
        landscape ? .landscapeRight : .portrait
    }

    override var prefersStatusBarHidden: Bool { true }
    override var prefersHomeIndicatorAutoHidden: Bool { true }
}
