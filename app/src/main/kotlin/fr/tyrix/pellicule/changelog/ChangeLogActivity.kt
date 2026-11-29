/*
 * ============================================================
 * Fichier   : ChangeLogActivity.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Écran « Nouveautés Pellicule » : affiche le journal des modifications (ChangeLog.kt)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : version installée en tête de l'écran
 *   - 2026-11-29 v003 : journal affiché dans la langue de l'appli (fr, en, es)
 * ============================================================
 */

package fr.tyrix.pellicule.changelog

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dot.gallery.R
import com.dot.gallery.ui.theme.GalleryTheme
import fr.tyrix.pellicule.debug.Trace

const val TAG_CHANGELOG = "CHANGELOG"

/** Activity autonome, ouverte par [ouvrir] depuis À propos ou l'écran Diagnostic. */
class ChangeLogActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Trace.etape(TAG_CHANGELOG, "écran Nouveautés affiché")
        setContent {
            GalleryTheme {
                EcranChangeLog(onRetour = { finish() })
            }
        }
    }

    companion object {
        fun ouvrir(context: Context) {
            context.startActivity(Intent(context, ChangeLogActivity::class.java))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EcranChangeLog(onRetour: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pellicule_changelog_titre)) },
                navigationIcon = {
                    IconButton(onClick = onRetour) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.pellicule_diag_retour)
                        )
                    }
                }
            )
        }
    ) { marges ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = marges.calculateTopPadding() + 8.dp,
                bottom = marges.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.pellicule_changelog_version_installee, ChangeLog.VERSION_COMPLETE),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.pellicule_changelog_base, ChangeLog.BASE_AMONT),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(ChangeLog.VERSIONS, key = { version -> version.revision }) { version ->
                CarteVersion(version)
            }
        }
    }
}

@Composable
private fun CarteVersion(version: VersionPellicule) {
    val langue = LocalConfiguration.current.locales[0].language
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${version.revision} · ${version.titre.dans(langue)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = version.date,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            version.changements.forEach { changement ->
                Text(
                    text = "•  ${changement.dans(langue)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/* §==========§ FIN ChangeLogActivity.kt §==========§ */
