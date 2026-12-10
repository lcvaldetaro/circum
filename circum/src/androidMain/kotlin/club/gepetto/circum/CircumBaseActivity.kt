package club.gepetto.circum

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity

open class CircumBaseActivity : AppCompatActivity() {
    var isActivityRecreated = false

    /**
     * Called when the activity is starting. Enables edge-to-edge display and checks if the activity is recreated.
     *
     * @param savedInstanceState If the activity is being re-initialized after previously being shut down then this Bundle contains the data it most recently supplied in onSaveInstanceState(Bundle). Note: Otherwise it is null.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        isActivityRecreated = savedInstanceState != null
    }
}
