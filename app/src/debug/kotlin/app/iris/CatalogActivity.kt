package app.iris

import android.app.Activity
import android.os.Bundle
import app.iris.designsystem.catalogIntent

/** Debug-only launcher entry ("Iris catalog") that opens the design system component catalog. */
class CatalogActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(catalogIntent(this))
        finish()
    }
}
