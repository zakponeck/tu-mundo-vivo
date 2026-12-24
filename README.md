# 🌍 Tu Mundo Vivo

Juego propio de simulación de mundo para Android, con arte y código originales. No copia WorldBox ni ningún otro juego: es una creación independiente de **zakponeck**.

## Qué puedes hacer
- Crear tierra, agua, arena, bosques, montañas, nieve, desierto y hielo con pincel ajustable.
- Provocar fuego, lava, rayos, meteoros, volcanes y terremotos; cambiar el clima (lluvia/nevada) o dejar que cambie solo.
- Soltar humanos, ovejas, lobos, vacas, cerdos, gallinas, osos, ciervos y barcos y mirar cómo viven: los humanos comen, construyen casas, cultivos y castillos, navegan y se reproducen; los herbívoros pastan y huyen; lobos y osos cazan.
- 4 reinos con nombre y color (Valle Verde, Río Azul, Monte Rosa, Bosque Claro) con épocas según su tamaño; pueden entrar en guerra y firmar la paz.
- Enfermedades que se contagian, minimapa con salto tocándolo, sonidos propios con botón de silencio y estadísticas completas en 📊 Datos.
- Zoom con pellizco: al acercar se ven aldeanos y soldados medievales con túnica por reino, animales distinguibles, casas de madera y castillos con torres y banderas.
- Menú moderno propio por categorías: Mundo, Seres, Construir, Poderes y Reinos.
- NPC con roles e inteligencia propia (aldeano, granjero, constructor, soldado y explorador): buscan comida, huyen, se refugian/curan, construyen según necesidad y patrullan/pelean en guerra. Animales con manada, huida, caza al más débil, pasto/agua y descanso; barcos con ruta.
- Sonidos propios sintetizados para poderes, desastres, clima y seres, con botón de silencio.
- v1.3.0: menú con iconos grandes por categorías, aldeas con caminos y límite de casas según población (las casas abandonadas en exceso se vuelven camino), etiquetas de reino pequeñas, textura pixel en el terreno, niños/ancianos/herramientas por rol e iconos de estado al zoom, sonidos con eco y ambiente, NPC que rodean agua/fuego, reparan ruinas, granjeros que replantan y guardado v3 que conserva rol/energía/objetivo (carga mundos v1/v2).
- Mover el mapa, pausa y velocidad x1/x2/x4.
- Guardar y cargar en 3 ranuras de mundos en el teléfono; se guarda solo al salir. El mundo de la v1.0.0 se sigue cargando.
- Mundo procedural nuevo con un toque, con biomas de desierto y hielo polar.

Sin anuncios, sin cuentas y sin internet. Android 7+ (minSdk 24), universal (sin código nativo: funciona en arm64, arm32, x86 y x86_64).

Créditos: zakponeck · vargvikernes05@gmail.com

## Compilar
`JAVA_HOME=~/jdk17 ANDROID_HOME=~/Android/Sdk TMV_KEYSTORE_FILE=... TMV_KEYSTORE_PASSWORD=... TMV_KEY_PASSWORD=... ./build.sh`
