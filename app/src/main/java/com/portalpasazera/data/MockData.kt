package com.portalpasazera.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue
import kotlin.random.Random

object MockData {

    val carriers = listOf(
        Carrier("pkp", "PKP Intercity", "PKP IC"),
        Carrier("pr", "POLREGIO", "POLREGIO"),
        Carrier("skm", "SKM Trójmiasto", "SKM"),
        Carrier("km", "Koleje Mazowieckie", "KM"),
        Carrier("wkd", "Warszawska Kolej Dojazdowa", "WKD")
    )

    private val pkp = carriers[0]
    private val pr = carriers[1]
    private val skm = carriers[2]
    private val km = carriers[3]
    private val wkd = carriers[4]

    val stations = listOf(
        Station("waw-c", "Warszawa Centralna", "Warszawa", 8),
        Station("waw-z", "Warszawa Zachodnia", "Warszawa", 9),
        Station("waw-w", "Warszawa Wschodnia", "Warszawa", 7),
        Station("waw-sr", "Warszawa Śródmieście", "Warszawa", 4),
        Station("krk", "Kraków Główny", "Kraków", 10),
        Station("gd-g", "Gdańsk Główny", "Gdańsk", 11),
        Station("gd-wr", "Gdańsk Wrzeszcz", "Gdańsk", 4),
        Station("gdy", "Gdynia Główna", "Gdynia", 8),
        Station("sop", "Sopot", "Sopot", 3),
        Station("wro", "Wrocław Główny", "Wrocław", 6),
        Station("poz", "Poznań Główny", "Poznań", 10),
        Station("kat", "Katowice", "Katowice", 9),
        Station("ldz", "Łódź Fabryczna", "Łódź", 8),
        Station("szc", "Szczecin Główny", "Szczecin", 5),
        Station("lub", "Lublin Główny", "Lublin", 5),
        Station("rze", "Rzeszów Główny", "Rzeszów", 4),
        Station("grm", "Grodzisk Mazowiecki", "Grodzisk Mazowiecki", 3)
    )

    fun stationById(id: String): Station = stations.first { it.id == id }
    fun stationByName(name: String): Station? = stations.firstOrNull { it.name.equals(name, true) }

    private fun t(hour: Int, minute: Int): LocalTime = LocalTime.of(hour % 24, minute % 60)

    private fun now(): LocalTime = RailwayClock.now().truncatedTo(ChronoUnit.MINUTES)
    private fun fromNow(minutes: Int): LocalTime = now().plusMinutes(minutes.toLong())

    fun buildWarszawaCentralnaDepartures(): List<StationBoardEntry> {
        val wawC = stationById("waw-c")
        val krk = stationById("krk")
        val gd = stationById("gd-g")
        val wro = stationById("wro")
        val poz = stationById("poz")
        val kat = stationById("kat")
        val sop = stationById("sop")
        val ldz = stationById("ldz")
        val gdy = stationById("gdy")

        fun dep(
            id: String, number: String, name: String?, cat: TrainCategory, carrier: Carrier,
            dest: Station, inMin: Int, platform: String, delay: Int = 0,
            status: ServiceStatus = if (delay > 0) ServiceStatus.DELAYED else ServiceStatus.ON_TIME,
            platformChanged: Boolean = false,
            via: List<String> = emptyList()
        ): StationBoardEntry {
            val sched = fromNow(inMin)
            val actual = sched.plusMinutes(delay.toLong())
            val train = TrainService(
                id = id,
                number = number,
                name = name,
                category = cat,
                carrier = carrier,
                origin = wawC,
                destination = dest,
                scheduledTime = sched,
                actualTime = actual,
                platform = platform,
                platformChanged = platformChanged,
                delayMinutes = delay,
                status = status,
                viaStations = via,
                boardType = BoardType.DEPARTURES,
                serviceDate = RailwayClock.today(),
                stops = buildTimeline(wawC, dest, sched, actual, platform)
            )
            return StationBoardEntry(
                train = train,
                time = sched,
                actualTime = actual,
                destinationLabel = dest.name,
                platform = platform,
                platformChanged = platformChanged,
                delayMinutes = delay,
                status = status,
                via = via
            )
        }

        return listOf(
            dep("t1", "3520", "Tatry", TrainCategory.IC, pkp, krk, 3, "4", 0,
                ServiceStatus.BOARDING, false, listOf("Warszawa Zach.", "Kraków Płaszów")),
            dep("t2", "1502", "Neptun", TrainCategory.EIP, pkp, gdy, 8, "2", 0,
                ServiceStatus.ON_TIME, false, listOf("Warszawa Wsch.", "Gdańsk Gł.", "Sopot")),
            dep("t3", "83412", null, TrainCategory.TLK, pkp, poz, 14, "7", 5,
                ServiceStatus.DELAYED, false, listOf("Warszawa Zach.", "Kutno")),
            dep("t4", "R 98421", null, TrainCategory.REGIO, pr, ldz, 19, "5", 0,
                ServiceStatus.ON_TIME, false, listOf("Warszawa Zach.", "Skierniewice")),
            dep("t5", "6110", "Fredro", TrainCategory.IC, pkp, wro, 27, "3", 12,
                ServiceStatus.DELAYED, true, listOf("Warszawa Zach.", "Częstochowa", "Opole")),
            dep("t6", "KM 91722", null, TrainCategory.KM, km, stationById("waw-z"), 32, "1", 0,
                ServiceStatus.ON_TIME, false, listOf("Warszawa Śródm.")),
            dep("t7", "4500", "Batory", TrainCategory.EIP, pkp, sop, 45, "2", 0,
                ServiceStatus.ON_TIME, false, listOf("Warszawa Wsch.", "Gdańsk Gł.")),
            dep("t8", "1412", "Silesia", TrainCategory.IC, pkp, kat, 58, "6", 0,
                ServiceStatus.CANCELLED, false, listOf("Częstochowa", "Sosnowiec")),
            dep("t9", "TLK 38110", "Małopolska", TrainCategory.TLK, pkp, krk, 75, "4", 3,
                ServiceStatus.DELAYED, false, listOf("Warszawa Zach.", "Kielce")),
            dep("t10", "R 77430", null, TrainCategory.REGIO, pr, stationById("waw-w"), 90, "8", 0,
                ServiceStatus.ON_TIME, false, emptyList()),
            dep("t11", "1300", "Krakus", TrainCategory.EIC, pkp, krk, 38, "3", 0,
                ServiceStatus.ON_TIME, false, listOf("Warszawa Zach.", "Częstochowa")),
            dep("t12", "WKD 3102", null, TrainCategory.REGIO, wkd, stationById("grm"), 24, "9", 0,
                ServiceStatus.ON_TIME, false, listOf("Warszawa Śródm. WKD", "Pruszków WKD"))
        ).sortedBy { it.actualTime }
    }

    fun buildWarszawaCentralnaArrivals(): List<StationBoardEntry> {
        val wawC = stationById("waw-c")
        val krk = stationById("krk")
        val gd = stationById("gd-g")
        val wro = stationById("wro")
        val poz = stationById("poz")
        val kat = stationById("kat")

        fun arr(
            id: String, number: String, name: String?, cat: TrainCategory, carrier: Carrier,
            origin: Station, inMin: Int, platform: String, delay: Int = 0,
            status: ServiceStatus = if (delay > 0) ServiceStatus.DELAYED else ServiceStatus.ON_TIME,
            platformChanged: Boolean = false,
            via: List<String> = emptyList()
        ): StationBoardEntry {
            val sched = fromNow(inMin)
            val actual = sched.plusMinutes(delay.toLong())
            val train = TrainService(
                id = id,
                number = number,
                name = name,
                category = cat,
                carrier = carrier,
                origin = origin,
                destination = wawC,
                scheduledTime = sched,
                actualTime = actual,
                platform = platform,
                platformChanged = platformChanged,
                delayMinutes = delay,
                status = status,
                viaStations = via,
                boardType = BoardType.ARRIVALS,
                serviceDate = RailwayClock.today(),
                stops = buildTimeline(origin, wawC, sched.minusMinutes(120), actual.minusMinutes(120), platform)
            )
            return StationBoardEntry(
                train = train,
                time = sched,
                actualTime = actual,
                destinationLabel = origin.name,
                platform = platform,
                platformChanged = platformChanged,
                delayMinutes = delay,
                status = status,
                via = via
            )
        }

        return listOf(
            arr("a1", "1511", "Neptun", TrainCategory.EIP, pkp, gd, 5, "2", 0,
                ServiceStatus.ON_TIME, false, listOf("Sopot", "Gdynia Gł.")),
            arr("a2", "3521", "Tatry", TrainCategory.IC, pkp, krk, 11, "4", 8,
                ServiceStatus.DELAYED, false, listOf("Kraków Płaszów")),
            arr("a3", "R 55210", null, TrainCategory.REGIO, pr, wro, 18, "6", 0,
                ServiceStatus.ON_TIME, false, listOf("Opole", "Częstochowa")),
            arr("a4", "83105", null, TrainCategory.TLK, pkp, poz, 26, "7", 0,
                ServiceStatus.ON_TIME, true, listOf("Kutno")),
            arr("a5", "1411", "Silesia", TrainCategory.IC, pkp, kat, 40, "5", 15,
                ServiceStatus.DELAYED, false, listOf("Sosnowiec", "Częstochowa")),
            arr("a6", "KM 44702", null, TrainCategory.KM, km, stationById("waw-w"), 52, "1", 0,
                ServiceStatus.ON_TIME, false, emptyList()),
            arr("a7", "EIP 4501", "Batory", TrainCategory.EIP, pkp, stationById("gdy"), 67, "2", 0,
                ServiceStatus.ON_TIME, false, listOf("Sopot", "Gdańsk Gł.")),
            arr("a8", "R 22019", null, TrainCategory.REGIO, pr, stationById("ldz"), 84, "8", 0,
                ServiceStatus.CANCELLED, false, listOf("Skierniewice"))
        ).sortedBy { it.actualTime }
    }

    fun buildTimeline(
        origin: Station,
        destination: Station,
        departure: LocalTime,
        actualDeparture: LocalTime,
        platform: String
    ): List<Stop> {
        // Build a plausible intermediate timeline based on common routes.
        val route = when {
            origin.id == "waw-c" && destination.id == "krk" -> listOf(
                stationById("waw-c") to 0,
                stationById("waw-z") to 12,
                Station("opo", "Opoczno Południe", "Opoczno", 2) to 68,
                Station("cnw", "Częstochowa Stradom", "Częstochowa", 2) to 108,
                Station("krp", "Kraków Płaszów", "Kraków", 4) to 145,
                stationById("krk") to 152
            )
            origin.id == "waw-c" && destination.id == "gdy" -> listOf(
                stationById("waw-c") to 0,
                stationById("waw-w") to 8,
                Station("ilo", "Iława Główna", "Iława", 4) to 95,
                Station("mlb", "Malbork", "Malbork", 3) to 145,
                stationById("gd-g") to 175,
                stationById("gd-wr") to 182,
                stationById("sop") to 190,
                stationById("gdy") to 198
            )
            origin.id == "waw-c" && destination.id == "wro" -> listOf(
                stationById("waw-c") to 0,
                stationById("waw-z") to 10,
                Station("czs", "Częstochowa", "Częstochowa", 4) to 110,
                Station("opo2", "Opole Główne", "Opole", 5) to 185,
                stationById("wro") to 235
            )
            origin.id == "waw-c" && destination.id == "poz" -> listOf(
                stationById("waw-c") to 0,
                stationById("waw-z") to 10,
                Station("kut", "Kutno", "Kutno", 4) to 75,
                Station("kon", "Konin", "Konin", 3) to 120,
                stationById("poz") to 165
            )
            origin.id == "waw-c" && destination.id == "kat" -> listOf(
                stationById("waw-c") to 0,
                stationById("waw-z") to 10,
                Station("czs2", "Częstochowa", "Częstochowa", 4) to 115,
                Station("sos", "Sosnowiec Główny", "Sosnowiec", 3) to 165,
                stationById("kat") to 175
            )
            origin.id == "krk" && destination.id == "waw-c" -> listOf(
                stationById("krk") to 0,
                Station("krp2", "Kraków Płaszów", "Kraków", 4) to 7,
                Station("cnw2", "Częstochowa Stradom", "Częstochowa", 2) to 44,
                stationById("waw-z") to 140,
                stationById("waw-c") to 152
            )
            origin.id == "gd-g" && destination.id == "waw-c" -> listOf(
                stationById("gd-g") to 0,
                stationById("gd-wr") to 7,
                stationById("sop") to 15,
                Station("mlb2", "Malbork", "Malbork", 3) to 35,
                Station("ilo2", "Iława Główna", "Iława", 4) to 80,
                stationById("waw-w") to 167,
                stationById("waw-c") to 175
            )
            else -> {
                // Generic 4-stop route
                val mid = stations.firstOrNull { it.id != origin.id && it.id != destination.id } ?: origin
                listOf(origin to 0, mid to 45, destination to 100)
            }
        }

        val delay = java.time.Duration.between(departure, actualDeparture).toMinutes().toInt().coerceAtLeast(0)
        val now = RailwayClock.now()
        return route.mapIndexed { index, (station, offset) ->
            val schedArr = if (index == 0) null else departure.plusMinutes(offset.toLong())
            val schedDep = if (index == route.lastIndex) null else departure.plusMinutes(offset.toLong() + if (index == 0) 0 else 2)
            val actArr = schedArr?.plusMinutes(delay.toLong())
            val actDep = schedDep?.plusMinutes(delay.toLong())
            val passed = when {
                actDep != null -> actDep.isBefore(now)
                actArr != null -> actArr.isBefore(now)
                else -> false
            }
            Stop(
                station = station,
                scheduledArrival = schedArr,
                scheduledDeparture = schedDep,
                actualArrival = actArr,
                actualDeparture = actDep,
                platform = if (index == 0) platform else ((index % 6) + 1).toString(),
                platformChanged = false,
                distanceKm = offset
            )
        }
    }

    fun buildConnections(origin: Station, destination: Station, date: LocalDate, time: LocalTime): List<RouteConnection> {
        // A few realistic-looking connections for common pairs, plus a generic fallback.
        val base = time.truncatedTo(ChronoUnit.MINUTES)
        val routes = mutableListOf<RouteConnection>()

        fun makeTrain(
            id: String, number: String, name: String?, cat: TrainCategory, carrier: Carrier,
            from: Station, to: Station, dep: LocalTime, duration: Int, platform: String, delay: Int = 0
        ): RouteLeg {
            val arr = dep.plusMinutes(duration.toLong())
            val actualDep = dep.plusMinutes(delay.toLong())
            val actualArr = arr.plusMinutes(delay.toLong())
            val train = TrainService(
                id = id, number = number, name = name, category = cat, carrier = carrier,
                origin = from, destination = to, scheduledTime = dep, actualTime = actualDep,
                platform = platform, delayMinutes = delay,
                status = if (delay > 0) ServiceStatus.DELAYED else ServiceStatus.ON_TIME,
                serviceDate = date,
                stops = buildTimeline(from, to, dep, actualDep, platform)
            )
            return RouteLeg(train, from, to, dep, actualDep, arr, actualArr, platform, ((platform.toIntOrNull() ?: 1) % 6 + 1).toString(), delay > 0 && delay % 2 == 0)
        }

        // Special case: Warszawa -> Krakow
        if (origin.id.startsWith("waw") && destination.id == "krk") {
            val dep1 = base.plusMinutes(20)
            val dep2 = base.plusMinutes(65)
            val dep3 = base.plusMinutes(110)
            routes += RouteConnection(
                id = "rc1", legs = listOf(makeTrain("rc1a", "3520", "Tatry", TrainCategory.IC, pkp, origin, destination, dep1, 152, "4", 0)),
                departureTime = dep1, arrivalTime = dep1.plusMinutes(152), totalMinutes = 152, transferMinutes = emptyList(), priceFromPln = 49
            )
            routes += RouteConnection(
                id = "rc2", legs = listOf(makeTrain("rc2a", "EIP 1302", "Polonia", TrainCategory.EIP, pkp, origin, destination, dep2, 135, "2", 0)),
                departureTime = dep2, arrivalTime = dep2.plusMinutes(135), totalMinutes = 135, transferMinutes = emptyList(), priceFromPln = 89
            )
            val legA = makeTrain("rc3a", "KM 91740", null, TrainCategory.KM, km, origin, stationById("waw-z"), dep3, 12, "1", 0)
            val legB = makeTrain("rc3b", "TLK 38110", "Małopolska", TrainCategory.TLK, pkp, stationById("waw-z"), destination, dep3.plusMinutes(28), 175, "5", 3)
            routes += RouteConnection(
                id = "rc3",
                legs = listOf(legA, legB),
                departureTime = dep3,
                arrivalTime = dep3.plusMinutes(28 + 175),
                totalMinutes = 28 + 175,
                transferMinutes = listOf(16),
                priceFromPln = 39
            )
            return routes
        }

        // Warszawa -> Gdansk
        if (origin.id.startsWith("waw") && destination.id == "gd-g") {
            val dep1 = base.plusMinutes(15)
            val dep2 = base.plusMinutes(75)
            routes += RouteConnection(
                id = "rg1", legs = listOf(makeTrain("rg1a", "EIP 1502", "Neptun", TrainCategory.EIP, pkp, origin, destination, dep1, 175, "2", 0)),
                departureTime = dep1, arrivalTime = dep1.plusMinutes(175), totalMinutes = 175, transferMinutes = emptyList(), priceFromPln = 99
            )
            routes += RouteConnection(
                id = "rg2", legs = listOf(makeTrain("rg2a", "IC 5104", "Baltic", TrainCategory.IC, pkp, origin, destination, dep2, 195, "3", 5)),
                departureTime = dep2, arrivalTime = dep2.plusMinutes(195 + 5), totalMinutes = 200, transferMinutes = emptyList(), priceFromPln = 59
            )
            return routes
        }

        // Krakow -> Warszawa
        if (origin.id == "krk" && destination.id.startsWith("waw")) {
            val dep1 = base.plusMinutes(25)
            val dep2 = base.plusMinutes(90)
            routes += RouteConnection(
                id = "rk1", legs = listOf(makeTrain("rk1a", "EIP 1301", "Polonia", TrainCategory.EIP, pkp, origin, destination, dep1, 135, "3", 0)),
                departureTime = dep1, arrivalTime = dep1.plusMinutes(135), totalMinutes = 135, transferMinutes = emptyList(), priceFromPln = 89
            )
            routes += RouteConnection(
                id = "rk2", legs = listOf(makeTrain("rk2a", "IC 3521", "Tatry", TrainCategory.IC, pkp, origin, destination, dep2, 152, "5", 8)),
                departureTime = dep2, arrivalTime = dep2.plusMinutes(160), totalMinutes = 160, transferMinutes = emptyList(), priceFromPln = 49
            )
            return routes
        }

        // Generic fallback
        val dep1 = base.plusMinutes(18)
        val dep2 = base.plusMinutes(78)
        val dep3 = base.plusMinutes(140)
        routes += RouteConnection(
            id = "g1", legs = listOf(makeTrain("g1a", "IC 2200", null, TrainCategory.IC, pkp, origin, destination, dep1, 140, "2", 0)),
            departureTime = dep1, arrivalTime = dep1.plusMinutes(140), totalMinutes = 140, transferMinutes = emptyList(), priceFromPln = 55
        )
        val mid = stations.firstOrNull { it.id != origin.id && it.id != destination.id && !it.id.startsWith("waw") } ?: stationById("poz")
        val legA = makeTrain("g2a", "R 4410", null, TrainCategory.REGIO, pr, origin, mid, dep2, 70, "4", 0)
        val legB = makeTrain("g2b", "IC 1812", null, TrainCategory.IC, pkp, mid, destination, dep2.plusMinutes(95), 85, "2", 0)
        routes += RouteConnection(
            id = "g2", legs = listOf(legA, legB), departureTime = dep2, arrivalTime = dep2.plusMinutes(180),
            totalMinutes = 180, transferMinutes = listOf(25), priceFromPln = 42
        )
        routes += RouteConnection(
            id = "g3", legs = listOf(makeTrain("g3a", "TLK 7701", null, TrainCategory.TLK, pkp, origin, destination, dep3, 165, "6", 10)),
            departureTime = dep3, arrivalTime = dep3.plusMinutes(175), totalMinutes = 175, transferMinutes = emptyList(), priceFromPln = 34
        )
        return routes
    }

    /**
     * Full-day board for a station and date: ~60-80 realistic services between
     * 05:00 and 23:40 with delays, cancellations, platform changes and archive
     * statuses for services that already left.
     */
    fun boardFor(station: Station, type: BoardType, date: LocalDate): List<StationBoardEntry> {
        val generated = generateDayBoard(station, type, date)
        val isToday = date == RailwayClock.today()
        if (station.id == "waw-c" && isToday) {
            // Keep the hand-crafted flagship services for today's board and
            // fill the rest of the day with generated traffic.
            val curated = if (type == BoardType.DEPARTURES) {
                buildWarszawaCentralnaDepartures()
            } else {
                buildWarszawaCentralnaArrivals()
            }
            val curatedMinutes = curated.map { it.time.hour * 60 + it.time.minute }
            val fillers = generated.filter { entry ->
                val minute = entry.time.hour * 60 + entry.time.minute
                curatedMinutes.none { kotlin.math.abs(it - minute) <= 4 }
            }
            return (curated + fillers).sortedBy { it.time }
        }
        return generated.sortedBy { it.time }
    }

    fun deriveStatus(
        date: LocalDate,
        time: LocalTime,
        delay: Int,
        cancelled: Boolean,
        type: BoardType,
        now: LocalDateTime = RailwayClock.nowDateTime()
    ): ServiceStatus {
        if (cancelled) return ServiceStatus.CANCELLED
        val moment = LocalDateTime.of(date, time)
        return when {
            moment.isBefore(now.minusMinutes(1)) -> when {
                type == BoardType.DEPARTURES ->
                    if (delay > 0) ServiceStatus.DEPARTED_DELAYED else ServiceStatus.DEPARTED
                else ->
                    if (delay > 0) ServiceStatus.ARRIVED_DELAYED else ServiceStatus.ARRIVED
            }
            moment.isBefore(now.plusMinutes(10)) -> ServiceStatus.BOARDING
            delay > 0 -> ServiceStatus.DELAYED
            else -> ServiceStatus.ON_TIME
        }
    }

    private fun generateDayBoard(station: Station, type: BoardType, date: LocalDate): List<StationBoardEntry> {
        val random = Random((station.id + type.name + date.toEpochDay()).hashCode())
        val others = stations.filter { it.id != station.id }
        val entries = mutableListOf<StationBoardEntry>()
        var minutes = 5 * 60 + random.nextInt(30)
        val endMinute = 23 * 60 + 40
        var index = 0
        while (minutes <= endMinute) {
            val sched = LocalTime.of(minutes / 60, minutes % 60)
            val category = weightedCategory(random)
            val carrier = carrierFor(category)
            val other = others[random.nextInt(others.size)]
            val intercity = category in TrainRarityCatalog.intercityCategories
            val number = when (category) {
                TrainCategory.REGIO -> "R ${21000 + random.nextInt(60000)}"
                TrainCategory.KM -> "KM ${90000 + random.nextInt(9000)}"
                TrainCategory.SKM -> "SKM ${3000 + random.nextInt(6000)}"
                else -> "${1000 + random.nextInt(8900)}"
            }
            val name = if (intercity && random.nextInt(100) < 65) {
                intercityNamePool[random.nextInt(intercityNamePool.size)]
            } else {
                null
            }
            val delay = when (val roll = random.nextInt(100)) {
                in 0..54 -> 0
                in 55..79 -> random.nextInt(2, 8)
                in 80..92 -> random.nextInt(8, 16)
                else -> random.nextInt(16, 26)
            }
            val cancelled = random.nextInt(100) < 4
            val platformChanged = random.nextInt(100) < 5
            val delayReason = if (delay > 0 && random.nextInt(100) < 40) {
                listOf(
                    "Opóźnienie pociągu przed stacją",
                    "Awaria infrastruktury kolejowej",
                    "Wymiana taboru"
                )[random.nextInt(3)]
            } else {
                null
            }
            val platform = (random.nextInt(station.platforms.coerceAtLeast(2)) + 1).toString()
            val actual = sched.plusMinutes(delay.toLong())
            val status = deriveStatus(date, actual, delay, cancelled, type)
            val origin = if (type == BoardType.DEPARTURES) station else other
            val destination = if (type == BoardType.DEPARTURES) other else station
            val via = listOf(others[random.nextInt(others.size)].city)
            val train = TrainService(
                id = "${station.id}-${type.name.lowercase()}-${date.toEpochDay()}-$index",
                number = number,
                name = name,
                category = category,
                carrier = carrier,
                origin = origin,
                destination = destination,
                scheduledTime = sched,
                actualTime = actual,
                platform = platform,
                platformChanged = platformChanged,
                delayMinutes = delay,
                delayReason = delayReason,
                status = status,
                viaStations = via,
                boardType = type,
                serviceDate = date,
                stops = buildTimeline(
                    origin,
                    destination,
                    if (type == BoardType.DEPARTURES) sched else sched.minusMinutes(90),
                    if (type == BoardType.DEPARTURES) actual else actual.minusMinutes(90),
                    platform
                )
            )
            entries += StationBoardEntry(
                train = train,
                time = sched,
                actualTime = actual,
                destinationLabel = if (type == BoardType.DEPARTURES) destination.name else origin.name,
                platform = platform,
                platformChanged = platformChanged,
                delayMinutes = delay,
                status = status,
                via = via
            )
            index++
            val peak = minutes in 6 * 60..9 * 60 || minutes in 15 * 60..18 * 60
            minutes += if (peak) random.nextInt(5, 12) else random.nextInt(9, 22)
        }
        return entries
    }

    private fun weightedCategory(random: Random): TrainCategory {
        val roll = random.nextInt(100)
        return when {
            roll < 30 -> TrainCategory.REGIO
            roll < 50 -> TrainCategory.IC
            roll < 62 -> TrainCategory.KM
            roll < 74 -> TrainCategory.TLK
            roll < 82 -> TrainCategory.EIP
            roll < 88 -> TrainCategory.EC
            roll < 94 -> TrainCategory.SKM
            else -> TrainCategory.EIC
        }
    }

    private fun carrierFor(category: TrainCategory): Carrier = when (category) {
        TrainCategory.IC, TrainCategory.EIC, TrainCategory.EIP, TrainCategory.EC, TrainCategory.TLK -> pkp
        TrainCategory.KM -> km
        TrainCategory.SKM -> skm
        TrainCategory.REGIO -> pr
    }

    private val intercityNamePool = listOf(
        "Tatry", "Neptun", "Batory", "Silesia", "Małopolska", "Fredro",
        "Krakus", "Polonia", "Baltic", "Kormoran", "Wawel", "Giewont"
    )

    fun liveAlerts(): List<LiveAlert> = listOf(
        LiveAlert(
            id = "al1",
            type = AlertType.PLATFORM_CHANGE,
            trainLabel = "IC 6110 Fredro",
            platformFrom = "1",
            platformTo = "3"
        ),
        LiveAlert(
            id = "al2",
            type = AlertType.DELAY,
            trainLabel = "TLK 83412",
            delayMinutes = 5
        ),
        LiveAlert(
            id = "al3",
            type = AlertType.CANCELLATION,
            trainLabel = "IC 1412 Silesia"
        )
    )
}
