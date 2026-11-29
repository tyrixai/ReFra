/*
 * ============================================================
 * Fichier   : DiagnosticActivity.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Écran Diagnostic caché (infos appli, médias, permissions, journaux, mode débogage)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-25 v002 : révision, mode léger, fluidité, bouton Nouveautés
 *   - 2026-11-28 v003 : interrupteurs compteur FPS et StrictMode
 *   - 2026-11-28 v004 : interrupteur « vignettes seules », commit git
 * ============================================================
 */

package fr.tyrix.pellicule.diagnostic

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dot.gallery.R
import com.dot.gallery.ui.theme.GalleryTheme
import fr.tyrix.pellicule.changelog.ChangeLogActivity
import fr.tyrix.pellicule.debug.DonneesDiagnostic
import fr.tyrix.pellicule.perf.CompteurFps
import fr.tyrix.pellicule.perf.ModeVignettesSeules
import fr.tyrix.pellicule.perf.SurveillanceFluidite
import fr.tyrix.pellicule.debug.ExportJournaux
import fr.tyrix.pellicule.debug.InfosDiagnostic
import fr.tyrix.pellicule.debug.JournalPersistant
import fr.tyrix.pellicule.debug.ReglagesDebogage
import fr.tyrix.pellicule.debug.Trace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

const val TAG_DIAGNOSTIC = "DIAGNOSTIC"

/**
 * Activity autonome (hors de la navigation de l'amont) : on l'ouvre par un Intent depuis
 * l'écran À propos, comme on redirigerait vers une page séparée en WebForms.
 * Pas de Hilt ici : tout ce dont l'écran a besoin est dans des objets Pellicule.
 */
class DiagnosticActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Trace.etape(TAG_DIAGNOSTIC, "écran Diagnostic affiché")
        setContent {
            GalleryTheme {
                EcranDiagnostic(onRetour = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EcranDiagnostic(onRetour: () -> Unit) {
    val context = LocalContext.current
    val portee = rememberCoroutineScope()
    /* Texte lu via stringResource (suit les changements de configuration), formaté au clic. */
    val formatJournauxVides = stringResource(R.string.pellicule_diag_journaux_vides)

    /* Incrémenté pour forcer une nouvelle collecte (après « Vider » ou bascule du mode). */
    var generation by remember { mutableIntStateOf(0) }
    val donnees by produceState<DonneesDiagnostic?>(initialValue = null, generation) {
        value = withContext(Dispatchers.IO) { InfosDiagnostic.collecter(context) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pellicule_diag_titre)) },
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
        val instantane = donnees
        if (instantane == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(marges),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.padding(8.dp))
                    Text(stringResource(R.string.pellicule_diag_chargement))
                }
            }
            return@Scaffold
        }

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
                CarteSection(stringResource(R.string.pellicule_diag_section_appli)) {
                    LigneInfo(stringResource(R.string.pellicule_diag_revision), instantane.revisionPellicule)
                    LigneInfo(stringResource(R.string.pellicule_diag_commit), fr.tyrix.pellicule.changelog.ChangeLog.COMMIT)
                    LigneInfo(stringResource(R.string.pellicule_diag_version), instantane.versionName)
                    LigneInfo(stringResource(R.string.pellicule_diag_version_code), instantane.versionCode.toString())
                    LigneInfo(stringResource(R.string.pellicule_diag_date_build), instantane.dateBuild)
                    LigneInfo(stringResource(R.string.pellicule_diag_application_id), instantane.applicationId)
                    LigneInfo(stringResource(R.string.pellicule_diag_type_build), instantane.typeBuild)
                    LigneInfo(stringResource(R.string.pellicule_mode_leger_titre), instantane.modeLeger.toString())
                }
            }
            item {
                CarteSection(stringResource(R.string.pellicule_diag_section_fluidite)) {
                    var compteurFpsActif by remember { mutableStateOf(CompteurFps.lire(context)) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.pellicule_diag_compteur_fps),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = compteurFpsActif,
                            onCheckedChange = { nouvelleValeur ->
                                CompteurFps.ecrire(context, nouvelleValeur)
                                compteurFpsActif = nouvelleValeur
                                Trace.etape(TAG_DIAGNOSTIC, "compteur FPS : $nouvelleValeur")
                            }
                        )
                    }
                    var vignettesSeules by remember { mutableStateOf(ModeVignettesSeules.lire(context)) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.pellicule_diag_vignettes_seules),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = stringResource(R.string.pellicule_diag_vignettes_seules_resume),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = vignettesSeules,
                            onCheckedChange = { nouvelleValeur ->
                                ModeVignettesSeules.ecrire(context, nouvelleValeur)
                                vignettesSeules = nouvelleValeur
                            }
                        )
                    }
                    if (instantane.fluidite.isEmpty()) {
                        Text(
                            text = stringResource(R.string.pellicule_diag_fluidite_vide),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    instantane.fluidite.forEach { stats ->
                        val detail = stringResource(
                            R.string.pellicule_diag_fluidite_ligne,
                            stats.nbFrames.toInt(),
                            String.format(Locale.ROOT, "%.1f", stats.pourcentageSaccades),
                            String.format(Locale.ROOT, "%.0f", stats.pireMs)
                        ) + (stats.premiereImageMs?.let { duree ->
                            " · " + stringResource(
                                R.string.pellicule_diag_premiere_image,
                                String.format(Locale.ROOT, "%.0f", duree)
                            )
                        } ?: "")
                        LigneInfo(
                            libelle = stats.ecran,
                            valeur = detail,
                            enErreur = stats.pourcentageSaccades > SurveillanceFluidite.SEUIL_ALERTE_POURCENT
                        )
                    }
                }
            }
            item {
                val inconnu = stringResource(R.string.pellicule_diag_inconnu)
                CarteSection(stringResource(R.string.pellicule_diag_section_bibliotheque)) {
                    LigneInfo(
                        stringResource(R.string.pellicule_diag_nb_medias),
                        instantane.nbMedias?.toString() ?: inconnu
                    )
                    LigneInfo(
                        stringResource(R.string.pellicule_diag_nb_albums),
                        instantane.nbAlbums?.toString() ?: inconnu
                    )
                }
            }
            item {
                val texteAccordee = stringResource(R.string.pellicule_diag_accordee)
                val texteRefusee = stringResource(R.string.pellicule_diag_refusee)
                CarteSection(stringResource(R.string.pellicule_diag_section_permissions)) {
                    instantane.permissions.forEach { permission ->
                        LigneInfo(
                            libelle = permission.nom,
                            valeur = if (permission.accordee) texteAccordee else texteRefusee,
                            enErreur = !permission.accordee
                        )
                    }
                }
            }
            item {
                CarteSection(stringResource(R.string.pellicule_diag_section_journaux)) {
                    LigneInfo(stringResource(R.string.pellicule_diag_taille_logs), instantane.tailleLogs)
                    LigneInfo(
                        stringResource(R.string.pellicule_diag_nb_fichiers),
                        instantane.nbFichiersPellicule.toString()
                    )
                    LigneInfo(
                        stringResource(R.string.pellicule_diag_dernier_crash),
                        instantane.dernierCrashNom ?: stringResource(R.string.pellicule_diag_aucun_crash),
                        enErreur = instantane.dernierCrashNom != null
                    )
                    instantane.dernierCrashExtrait?.let { extrait ->
                        SelectionContainer {
                            Text(
                                text = extrait,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }
            item {
                CarteSection(stringResource(R.string.pellicule_diag_mode_debogage)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.pellicule_diag_mode_debogage_resume),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = instantane.modeDebogage,
                            onCheckedChange = { nouvelleValeur ->
                                ReglagesDebogage.ecrireModeDebogage(context, nouvelleValeur)
                                Trace.etape(TAG_DIAGNOSTIC, "mode débogage : $nouvelleValeur")
                                generation++
                            }
                        )
                    }
                    if (com.dot.gallery.BuildConfig.DEBUG) {
                        Text(
                            text = stringResource(R.string.pellicule_diag_trace_toujours_debug),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        /* StrictMode : utile pour repérer les accès disque sur le thread UI,
                           mais ralentit et fausse les mesures de fluidité. */
                        var strictModeActif by remember { mutableStateOf(ReglagesDebogage.lireStrictMode(context)) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.pellicule_diag_strictmode),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = strictModeActif,
                                onCheckedChange = { nouvelleValeur ->
                                    ReglagesDebogage.ecrireStrictMode(context, nouvelleValeur)
                                    strictModeActif = nouvelleValeur
                                    Trace.etape(TAG_DIAGNOSTIC, "StrictMode au prochain lancement : $nouvelleValeur")
                                }
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            portee.launch { ExportJournaux.partager(context) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.pellicule_diag_exporter))
                    }
                    OutlinedButton(
                        onClick = {
                            portee.launch {
                                val nbSupprimes = withContext(Dispatchers.IO) { JournalPersistant.vider() }
                                Trace.etape(TAG_DIAGNOSTIC, "$nbSupprimes fichier(s) supprimé(s)")
                                Toast.makeText(
                                    context,
                                    String.format(Locale.FRANCE, formatJournauxVides, nbSupprimes),
                                    Toast.LENGTH_SHORT
                                ).show()
                                generation++
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.pellicule_diag_vider))
                    }
                    OutlinedButton(
                        onClick = { ChangeLogActivity.ouvrir(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.pellicule_changelog_bouton))
                    }
                }
            }
        }
    }
}

@Composable
private fun CarteSection(titre: String, contenu: @Composable () -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = titre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            contenu()
        }
    }
}

@Composable
private fun LigneInfo(libelle: String, valeur: String, enErreur: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = libelle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        SelectionContainer {
            Text(
                text = valeur,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enErreur) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/* §==========§ FIN DiagnosticActivity.kt §==========§ */
