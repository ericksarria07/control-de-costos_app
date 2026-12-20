package com.ericksv.gastos.data

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.Build
import android.os.ParcelFileDescriptor
import java.time.LocalDate

/**
 * Copia automática de Android. Qué se copia, y que sea solo con cifrado, lo deciden las reglas de res/xml.
 * Aquí no existe GastosApp: durante la copia Android abre el proceso sin ella.
 */
class CopyAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        super.onFullBackup(data)
        // Sin cifrado Android no copia nada y tampoco avisa; en ese caso no se anota la fecha.
        val encrypted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            data.transportFlags and FLAG_CLIENT_SIDE_ENCRYPTION_ENABLED != 0
        if (encrypted) CopyStatus(this).markDone(LocalDate.now())
    }

    // Solo se usan en el otro tipo de copia de Android, por claves.
    override fun onBackup(old: ParcelFileDescriptor?, data: BackupDataOutput?, new: ParcelFileDescriptor?) = Unit
    override fun onRestore(data: BackupDataInput?, version: Int, new: ParcelFileDescriptor?) = Unit
}
