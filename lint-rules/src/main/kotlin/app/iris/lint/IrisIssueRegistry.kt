package app.iris.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

class IrisIssueRegistry : IssueRegistry() {
    override val issues = DesignSystemDetector.ALL
    override val api = CURRENT_API
    override val vendor = Vendor(vendorName = "Iris")
}
