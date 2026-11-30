package com.momken.health.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class UserSession(val accessToken:String,val expiresAt:String,val userId:String)
interface SessionStore { fun save(session:UserSession); fun read():UserSession?; fun clear() }

class AndroidSessionStore(context:Context):SessionStore {
 private val prefs=context.getSharedPreferences("momken_health_session",Context.MODE_PRIVATE)
 private val alias="momken_health_session_key"
 override fun save(session:UserSession) {
  val plain=listOf(session.accessToken,session.expiresAt,session.userId).joinToString("\n")
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
  val encrypted=cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
  prefs.edit().putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).putString("data",Base64.encodeToString(encrypted,Base64.NO_WRAP)).apply()
 }
 override fun read():UserSession? {
  val iv=prefs.getString("iv",null)?:return null;val data=prefs.getString("data",null)?:return null
  return runCatching {
   val cipher=Cipher.getInstance("AES/GCM/NoPadding")
   cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)))
   val plain=cipher.doFinal(Base64.decode(data,Base64.NO_WRAP)).toString(StandardCharsets.UTF_8)
   val parts=plain.split("\n",limit=3);if(parts.size!=3)return null
   UserSession(parts[0],parts[1],parts[2])
  }.getOrNull()
 }
 override fun clear(){prefs.edit().clear().apply();runCatching{keyStore().deleteEntry(alias)}}
 private fun key():SecretKey {
  val store=keyStore();(store.getKey(alias,null) as? SecretKey)?.let{return it}
  val gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
  gen.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
  return gen.generateKey()
 }
 private fun keyStore():KeyStore=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
}
