package app.iris.designsystem

import android.content.Context
import android.content.Intent
import com.airbnb.android.showkase.annotation.ShowkaseRoot
import com.airbnb.android.showkase.annotation.ShowkaseRootModule
import com.airbnb.android.showkase.models.Showkase

/** Root of the component catalog, in every build; the app only offers it in debug builds. */
@ShowkaseRoot
class IrisShowkaseRoot : ShowkaseRootModule

/** The Showkase browser, listing every @ShowkaseComposable in this module. */
fun catalogIntent(context: Context): Intent = Showkase.getBrowserIntent(context)
