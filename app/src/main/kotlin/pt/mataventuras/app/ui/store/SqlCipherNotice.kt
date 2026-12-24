package pt.mataventuras.app.ui.store

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R

/**
 * The SQLCipher copyright notice, conditions, and disclaimer, which its licence
 * requires a binary distribution to reproduce.
 */
@Composable
internal fun SqlCipherNotice(modifier: Modifier = Modifier) {
    Column(modifier.testTag("sqlcipher-notice"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.store_licence_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.store_sqlcipher_licence), style = MaterialTheme.typography.bodySmall)
    }
}
