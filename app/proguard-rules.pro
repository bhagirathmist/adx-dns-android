# Keep OkHttp, DNS models, and Android entry points safe for R8 release shrinking
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

-keep class com.shielddns.adblock.ShieldDnsApp { *; }
-keep class com.shielddns.adblock.vpn.ShieldVpnService { *; }
-keep class com.shielddns.adblock.vpn.BootReceiver { *; }
-keep class com.shielddns.adblock.vpn.ShieldTileService { *; }
-keep class com.shielddns.adblock.MainActivity { *; }
