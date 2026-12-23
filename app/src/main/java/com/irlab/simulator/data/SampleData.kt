package com.irlab.simulator.data

private fun p(w: Int, i: Double, wd: Int, g: String, d: String) = Peak(w, i.toFloat(), wd.toFloat(), g, d)

const val OH = "O-H"
const val NH = "N-H"
const val AMIDE = "Amide"
const val ACID = "Carboxylic acid"
const val CO2 = "C=O"
const val CO = "C-O"
const val CN = "C-N"
const val CHL = "C-H (aliphatic)"
const val CHR = "C-H (aromatic)"
const val CC = "C=C (aromatic)"

val GROUPS = listOf(OH, NH, AMIDE, ACID, CO2, CO, CN, "C=N", CHL, CHR, CC)

val STEPS = listOf("Power", "Warm-up", "Background", "Sample", "Insert", "Scans", "Resolution", "Start",
    "Scanning", "Interferogram", "FT", "Spectrum", "Peaks", "Groups", "Report")

val DATA: Map<String, List<Peak>> = linkedMapOf(
    "Paracetamol" to listOf(p(3325,.5,35,NH,"N–H مط لأميد ثانوي"), p(3160,.45,120,OH,"O–H فينولي مرتبط بهيدروجين (عريضة)"),
        p(1650,.9,22,AMIDE,"C=O أميد (Amide I)"), p(1565,.6,20,AMIDE,"انحناء N–H مع C–N (Amide II)"),
        p(1510,.7,18,CC,"C=C حلقة أروماتية"), p(1260,.65,25,CO,"C–O فينولي"), p(835,.6,15,CHR,"انحناء C–H خارج المستوى لحلقة بارا")),
    "Aspirin" to listOf(p(3000,.4,200,ACID,"O–H حمض كربوكسيلي (عريضة جداً)"), p(1750,.9,18,CO2,"C=O إستر (أسيتات)"),
        p(1690,.85,18,ACID,"C=O حمض كربوكسيلي"), p(1605,.4,15,CC,"C=C حلقة أروماتية"), p(1220,.8,25,CO,"C–O إستر"),
        p(1190,.6,18,CO,"C–O حمض"), p(755,.5,14,CHR,"استبدال أورثو")),
    "Acetanilide" to listOf(p(3290,.6,30,NH,"N–H أميد ثانوي"), p(1665,.9,20,AMIDE,"C=O أميد I"), p(1600,.4,15,CC,"C=C أروماتي"),
        p(1550,.7,20,AMIDE,"أميد II"), p(750,.7,14,CHR,"استبدال أحادي"), p(690,.6,12,CHR,"استبدال أحادي")),
    "Benzene" to listOf(p(3035,.4,25,CHR,"C–H أروماتي مط"), p(1480,.6,18,CC,"C=C حلقة"), p(675,1.0,14,CHR,"انحناء C–H خارج المستوى")),
    "Ethanol" to listOf(p(3350,.8,220,OH,"O–H كحول مرتبط (عريضة)"), p(2975,.6,40,CHL,"C–H مط"), p(1380,.3,20,CHL,"انحناء CH₃"), p(1050,.9,40,CO,"C–O كحول أولي")),
    "Acetone" to listOf(p(2965,.25,35,CHL,"C–H مط"), p(1715,1.0,20,CO2,"C=O كيتون"), p(1365,.5,15,CHL,"انحناء CH₃"), p(1220,.6,22,CO2,"C–C(=O)–C مط")),
    "Glucose" to listOf(p(3350,.8,250,OH,"O–H متعددة (عريضة)"), p(2900,.3,50,CHL,"C–H مط"), p(1150,.6,40,CO,"C–O"), p(1020,.9,50,CO,"C–O كحول/إيثر")),
    "Sodium Chloride" to listOf(),
    "Water" to listOf(p(3400,.9,300,OH,"O–H مط"), p(1640,.5,40,OH,"H–O–H انحناء")),
    "Benzocaine" to listOf(p(3410,.6,30,NH,"N–H مط لأمين أولي"), p(1680,.9,20,CO2,"C=O إستر مقترن"), p(1600,.7,18,CC,"C=C أروماتي"), p(1280,.8,25,CO,"C–O إستر"), p(840,.5,14,CHR,"استبدال بارا")),
    "Caffeine" to listOf(p(3110,.3,20,CHR,"C–H أروماتي"), p(1700,.9,18,CO2,"C=O كربونيل"), p(1660,.95,20,CO2,"C=O أميدي"), p(1550,.6,18,"C=N","C=N حلقة"), p(1230,.4,20,CN,"C–N مط")),
    "Ibuprofen" to listOf(p(3000,.5,200,ACID,"O–H حمض كربوكسيلي (عريضة)"), p(1720,.95,20,CO2,"C=O حمض"), p(1510,.4,15,CC,"C=C أروماتي"), p(1230,.6,22,CO,"C–O حمض"), p(780,.5,14,CHR,"استبدال بارا")),
    "Nicotine" to listOf(p(2960,.7,45,CHL,"C–H أليفاتي"), p(1577,.6,18,CC,"حلقة البيريدين C=C / C=N"), p(1520,.3,15,CC,"C=C حلقة"), p(1320,.5,20,CN,"C–N مط")),
    "Citric Acid" to listOf(p(3490,.7,180,OH,"O–H عريضة"), p(1730,.95,30,CO2,"C=O أحماض"), p(1420,.4,25,CHL,"انحناء C–H"), p(1200,.7,35,CO,"C–O")),
    "Urea" to listOf(p(3440,.8,40,NH,"N–H مط لا متماثل"), p(3350,.7,40,NH,"N–H مط متماثل"), p(1680,.9,22,AMIDE,"C=O أميدي"), p(1620,.7,18,NH,"انحناء NH₂"), p(1150,.4,20,CN,"C–N")),
    "Toluene" to listOf(p(3030,.4,25,CHR,"C–H أروماتي"), p(2920,.45,25,CHL,"C–H أليفاتي (CH₃)"), p(1600,.35,14,CC,"C=C أروماتي"), p(1490,.6,16,CC,"C=C حلقة"), p(730,1.0,14,CHR,"استبدال أحادي")),
    "Phenol" to listOf(p(3350,.8,180,OH,"O–H فينولي (عريضة)"), p(3040,.3,25,CHR,"C–H أروماتي"), p(1595,.6,18,CC,"C=C أروماتي"), p(1220,.8,30,CO,"C–O فينولي"), p(750,.8,14,CHR,"استبدال أحادي")),
    "Salicylic Acid" to listOf(p(3200,.5,200,OH,"O–H (عريضة)"), p(1660,.95,22,ACID,"C=O حمض بروابط هيدروجينية"), p(1610,.6,16,CC,"C=C أروماتي"), p(1250,.7,25,CO,"C–O"), p(760,.6,14,CHR,"استبدال أورثو")),
    "Cholesterol" to listOf(p(3400,.6,150,OH,"O–H كحولي"), p(2930,.9,60,CHL,"C–H مط"), p(1460,.5,25,CHL,"انحناء C–H"), p(1050,.6,30,CO,"C–O كحول ثانوي")),
    "Glycerol" to listOf(p(3300,.85,220,OH,"O–H (عريضة)"), p(2930,.45,45,CHL,"C–H مط"), p(1420,.3,30,CHL,"انحناء C–H"), p(1040,.95,50,CO,"C–O كحول")),
    "Acetic Acid" to listOf(p(3000,.6,230,ACID,"O–H حمض (عريضة)"), p(1710,.95,22,CO2,"C=O حمض"), p(1410,.4,22,CHL,"انحناء C–H"), p(1280,.7,30,CO,"C–O")),
    "Sodium Bicarbonate" to listOf(p(1630,.6,40,CO2,"C=O مط لأيون البيكربونات"), p(1300,.85,50,CO,"C–O لأيون البيكربونات"), p(1000,.6,25,CO,"C–OH مط"), p(835,.7,14,CO,"انحناء خارج المستوى للكربونات")),
    "Ammonia" to listOf(p(3330,.7,60,NH,"N–H مط"), p(1620,.6,40,NH,"انحناء N–H"), p(950,.9,30,NH,"اهتزاز N–H (wag)")),
)

val EXTRA = mapOf("Sodium Chloride" to "ملح أيوني: لا يمتص في MIR فيظهر الطيف شبه مسطح.")

val LV: Map<String, List<String>> = run {
    val beg = listOf("Ethanol", "Acetone", "Water")
    val int = beg + listOf("Benzene", "Glucose", "Acetanilide")
    mapOf("beg" to beg, "int" to int, "adv" to DATA.keys.filter { it !in int })
}
