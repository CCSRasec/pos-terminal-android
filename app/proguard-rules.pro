# Modelos serializados pelo kotlinx.serialization nas rotas de navegação.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
}
