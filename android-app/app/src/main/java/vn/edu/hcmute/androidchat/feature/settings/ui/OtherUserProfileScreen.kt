package vn.edu.hcmute.androidchat.feature.settings.ui
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.settings.OtherProfileState
@Composable fun OtherUserProfileScreen(state:OtherProfileState,baseUrl:String,onBack:()->Unit,onRetry:()->Unit) {
    Scaffold(modifier=Modifier.testTag("other_user_profile"),topBar={SettingsRouteTopBar(stringResource(R.string.ui15_profile),onBack,"other_profile_title")}) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center).testTag("other_profile_loading"))
                state.failed || state.profile==null -> Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.ui15_unavailable))
                    TextButton(onClick=onRetry) {Text(stringResource(R.string.ui14_retry))}
                }
                else -> ProfileScreen(state.profile.user,baseUrl,state.profile.fields,hideEmptyFields=true)
            }
        }
    }
}
