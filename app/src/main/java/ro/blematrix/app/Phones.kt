package ro.blematrix.app

/** Lista de telefoane, în ordinea primită, fiecare cu brandul lui. */
object Phones {
    val all: List<Pair<String, String>> = listOf(
        "Samsung Galaxy S24" to "Samsung", "Samsung Galaxy S23" to "Samsung", "Samsung Galaxy S22" to "Samsung",
        "Samsung Galaxy S21" to "Samsung", "Samsung Galaxy S20" to "Samsung", "Samsung Galaxy A55" to "Samsung",
        "Samsung Galaxy A54" to "Samsung", "Samsung Galaxy A35" to "Samsung", "Samsung Galaxy A34" to "Samsung",
        "Samsung Galaxy A15" to "Samsung",
        "iPhone 16" to "Apple", "iPhone 15" to "Apple", "iPhone 14" to "Apple", "iPhone 13" to "Apple",
        "iPhone 12" to "Apple", "iPhone 11" to "Apple", "iPhone SE" to "Apple",
        "Xiaomi 14" to "Xiaomi", "Xiaomi 13" to "Xiaomi", "Xiaomi 12" to "Xiaomi",
        "Redmi Note 13" to "Redmi", "Redmi Note 12" to "Redmi", "Redmi 13C" to "Redmi",
        "POCO X6" to "POCO", "POCO F6" to "POCO",
        "Huawei Pura 70" to "Huawei", "Huawei P60 Pro" to "Huawei", "Huawei Nova 12" to "Huawei",
        "Honor Magic6 Pro" to "Honor", "Honor 90" to "Honor",
        "OPPO Find X7" to "OPPO", "OPPO Reno 11" to "OPPO", "OPPO A78" to "OPPO",
        "OnePlus 12" to "OnePlus", "OnePlus 11" to "OnePlus", "OnePlus Nord 3" to "OnePlus",
        "Realme GT 6" to "Realme", "Realme 12 Pro" to "Realme",
        "Vivo X100" to "Vivo", "Vivo V30" to "Vivo",
        "Motorola Edge 50" to "Motorola", "Motorola Razr 50" to "Motorola", "Motorola Moto G84" to "Motorola",
        "Google Pixel 9" to "Google Pixel", "Google Pixel 8" to "Google Pixel", "Google Pixel 7" to "Google Pixel",
        "Sony Xperia 1 V" to "Sony", "Sony Xperia 10 V" to "Sony",
        "ASUS Zenfone 11" to "ASUS", "ASUS ROG Phone 8" to "ASUS",
        "Nokia G42" to "Nokia", "Nokia XR21" to "Nokia",
        "HMD Skyline" to "HMD",
        "Nothing Phone (2)" to "Nothing", "Nothing Phone (2a)" to "Nothing", "CMF Phone 1" to "Nothing",
        "ZTE Blade V50" to "ZTE", "Nubia Z60 Ultra" to "Nubia", "RedMagic 9 Pro" to "RedMagic",
        "TCL 50" to "TCL", "Alcatel 3L" to "Alcatel", "HTC U23 Pro" to "HTC", "Meizu 21" to "Meizu",
        "Sharp Aquos R8" to "Sharp", "Panasonic Eluga" to "Panasonic", "CAT S75" to "CAT",
        "Fairphone 5" to "Fairphone", "Ulefone Armor 24" to "Ulefone", "Doogee V Max" to "Doogee",
        "Blackview BV9300" to "Blackview", "Oukitel WP30 Pro" to "Oukitel", "AGM Glory" to "AGM",
        "Unihertz Tank 3" to "Unihertz", "Cubot KingKong" to "Cubot", "UMIDIGI Bison" to "UMIDIGI",
        "BLU G93" to "BLU", "Tecno Camon 30" to "Tecno", "Tecno Spark 20" to "Tecno",
        "Infinix Note 40" to "Infinix", "Infinix Zero 30" to "Infinix", "itel S23" to "itel",
        "Lenovo Legion Phone Duel" to "Lenovo", "LG V60 ThinQ" to "LG", "LG G8 ThinQ" to "LG",
        "BlackBerry KEY2" to "BlackBerry", "BlackBerry Priv" to "BlackBerry",
        "Microsoft Lumia 950" to "Microsoft", "Microsoft Lumia 650" to "Microsoft",
        "Vertu Signature Touch" to "Vertu", "Doro 8100" to "Doro", "Emporia Smart.5" to "Emporia",
        "Crosscall Core-X5" to "Crosscall", "Sonim XP10" to "Sonim", "Gigaset GX6" to "Gigaset",
        "Wiko T50" to "Wiko", "Allview Soul X10" to "Allview", "Prestigio Grace" to "Prestigio",
        "Maxcom MS" to "Maxcom", "Energizer Hardcase" to "Energizer", "Philips Xenium" to "Philips",
    )

    /** Brandurile principale, în ordinea cerută. */
    val mainBrands = listOf(
        "Samsung", "Apple", "Xiaomi", "Redmi", "POCO", "Huawei", "Honor", "Motorola", "OnePlus",
        "OPPO", "Vivo", "Realme", "Google Pixel", "Nokia", "Sony", "ASUS", "Nothing", "Lenovo",
    )

    val otherBrands: List<String> = all.map { it.second }.distinct().filter { it !in mainBrands }

    fun models(brand: String) = all.filter { it.second == brand }.map { it.first }
}
