# 🌍 Tu Mundo Vivo

Juego propio de simulación de mundo para Android, con arte y código originales. No copia WorldBox ni ningún otro juego: es una creación independiente de **zakponeck**.

## Qué puedes hacer
- Crear tierra, agua, arena, bosques, montañas, nieve, desierto y hielo con pincel ajustable.
- Provocar fuego, lava, rayos, meteoros, volcanes y terremotos; cambiar el clima (lluvia/nevada) o dejar que cambie solo.
- Soltar humanos, ovejas, lobos, vacas, cerdos, gallinas, osos, ciervos y barcos y mirar cómo viven: los humanos comen, construyen casas, cultivos y castillos, navegan y se reproducen; los herbívoros pastan y huyen; lobos y osos cazan.
- 4 reinos con nombre y color (Valle Verde, Río Azul, Monte Rosa, Bosque Claro) con épocas según su tamaño; pueden entrar en guerra y firmar la paz.
- Enfermedades que se contagian, minimapa con salto tocándolo, sonidos propios con botón de silencio y estadísticas completas en 📊 Datos.
- Zoom con pellizco, mover el mapa, pausa y velocidad x1/x2/x4.
- Guardar y cargar en 3 ranuras de mundos en el teléfono; se guarda solo al salir. El mundo de la v1.0.0 se sigue cargando.
- Mundo procedural nuevo con un toque, con biomas de desierto y hielo polar.

Sin anuncios, sin cuentas y sin internet. Android 7+ (minSdk 24), universal (sin código nativo: funciona en arm64, arm32, x86 y x86_64).

Créditos: zakponeck · vargvikernes05@gmail.com

## Compilar
`JAVA_HOME=~/jdk17 ANDROID_HOME=~/Android/Sdk TMV_KEYSTORE_FILE=... TMV_KEYSTORE_PASSWORD=... TMV_KEY_PASSWORD=... ./build.sh`
