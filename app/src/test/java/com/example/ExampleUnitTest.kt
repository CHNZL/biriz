package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testVeliKatilimKoduGenerationRules() {
    val prohibitedChars = setOf('Ç', 'Ğ', 'İ', 'Ö', 'Ş', 'Ü', 'ç', 'ğ', 'ı', 'i', 'ö', 'ş', 'ü', 'I', '1', 'O', '0', 'S', '5')

    for (i in 1..200) {
      val code = com.example.util.TurkishTextHelper.generateVeliKatilimKodu()
      assertEquals("Code must be exactly 8 characters", 8, code.length)
      for (char in code) {
        assertFalse(
          "Code contains prohibited or confusing char '$char' in '$code'",
          prohibitedChars.contains(char)
        )
        assertTrue(
          "Code must only contain uppercase letters and digits: '$char'",
          char in 'A'..'Z' || char in '0'..'9'
        )
      }
    }
  }

  @Test
  fun testTurkishUpperCaseConversion() {
    assertEquals("VELİ ŞAHİN", com.example.util.TurkishTextHelper.toTurkishUpperCase("veli şahin"))
    assertEquals("ÖMER ÇELİK", com.example.util.TurkishTextHelper.toTurkishUpperCase("ömer çelik"))
    assertEquals("IŞIL GÜNER", com.example.util.TurkishTextHelper.toTurkishUpperCase("ışıl güner"))
    assertEquals("AHMET YILMAZ", com.example.util.TurkishTextHelper.toTurkishUpperCase("ahmet yılmaz"))
  }

  @Test
  fun testScheduleTimeCalculations() {
    val helper = com.example.util.ScheduleHelper
    assertEquals("09:10", helper.addMinutes("08:30", 40))
    assertEquals("09:25", helper.addMinutes("09:10", 15))
    assertEquals("10:05", helper.addMinutes("09:25", 40))
    assertEquals("12:40", helper.addMinutes("11:50", 50))
  }

  @Test
  fun testScheduleTimelineMatchesImageSpec() {
    val config = com.example.data.model.ScheduleConfig(
      dailyLessonCount = 6,
      firstLessonStartTime = "08:30",
      lessonDurationMinutes = 40,
      recessDurations = listOf(15, 15, 10, 15, 15),
      isLunchBreakActive = true,
      lunchAfterLessonIndex = 4,
      lunchDurationMinutes = 50
    )

    val defaultLessons = com.example.util.ScheduleHelper.generateDefaultWeeklySchedule()
    val mondayLessons = defaultLessons.filter { it.dayOfWeek == "PZT" }
    val timeline = com.example.util.ScheduleHelper.calculateTimeline(config, mondayLessons)

    // Check 1. Lesson: 08:30 - 09:10
    val l1 = timeline[0] as com.example.data.model.ScheduleTimelineItem.LessonSlot
    assertEquals(1, l1.lessonIndex)
    assertEquals("08:30", l1.startTime)
    assertEquals("09:10", l1.endTime)
    assertEquals("TÜRKÇE", l1.lesson?.subjectName)

    // Check 1. Recess: 09:10 - 09:25 (15 dk)
    val r1 = timeline[1] as com.example.data.model.ScheduleTimelineItem.RecessSlot
    assertEquals("09:10", r1.startTime)
    assertEquals("09:25", r1.endTime)
    assertEquals(15, r1.durationMinutes)

    // Check 2. Lesson: 09:25 - 10:05 (Matematik)
    val l2 = timeline[2] as com.example.data.model.ScheduleTimelineItem.LessonSlot
    assertEquals(2, l2.lessonIndex)
    assertEquals("09:25", l2.startTime)
    assertEquals("10:05", l2.endTime)
    assertEquals("MATEMATİK", l2.lesson?.subjectName)

    // Check 3. Recess: 11:00 - 11:10 (10 dk - custom flexible recess)
    val r3 = timeline[5] as com.example.data.model.ScheduleTimelineItem.RecessSlot
    assertEquals("11:00", r3.startTime)
    assertEquals("11:10", r3.endTime)
    assertEquals(10, r3.durationMinutes)

    // Check 4. Lesson: 11:10 - 11:50 (Sosyal Bilgiler)
    val l4 = timeline[6] as com.example.data.model.ScheduleTimelineItem.LessonSlot
    assertEquals(4, l4.lessonIndex)
    assertEquals("11:10", l4.startTime)
    assertEquals("11:50", l4.endTime)

    // Check Lunch Break: 11:50 - 12:40 (50 dk)
    val lunch = timeline[7] as com.example.data.model.ScheduleTimelineItem.LunchBreakSlot
    assertEquals(4, lunch.afterLessonIndex)
    assertEquals("11:50", lunch.startTime)
    assertEquals("12:40", lunch.endTime)
    assertEquals(50, lunch.durationMinutes)

    // Check 5. Lesson: 12:40 - 13:20 (Müzik)
    val l5 = timeline[8] as com.example.data.model.ScheduleTimelineItem.LessonSlot
    assertEquals(5, l5.lessonIndex)
    assertEquals("12:40", l5.startTime)
    assertEquals("13:20", l5.endTime)
    assertEquals("MÜZİK", l5.lesson?.subjectName)
  }

  @Test
  fun testTwentyLessonColorsPalette() {
    val palette = com.example.util.ScheduleHelper.LESSON_COLOR_PALETTE
    assertEquals("Must have exactly 20 colors in palette", 20, palette.size)

    val keys = palette.map { it.key }
    assertEquals("All keys must be unique", 20, keys.distinct().size)

    // Check that getColorsForTheme returns valid pairs
    val navy = com.example.util.ScheduleHelper.getColorsForTheme("NAVY")
    assertEquals("#13294B", navy.first)
    assertEquals("#1E3A8A", navy.second)

    val coral = com.example.util.ScheduleHelper.getColorsForTheme("CORAL")
    assertEquals("#BE123C", coral.first)
    assertEquals("#F43F5E", coral.second)
  }

  @Test
  fun testIdenticalLessonColorSynchronization() {
    val lessons = mutableListOf(
      com.example.data.model.ScheduleLesson("PZT", 1, "VATANDAŞLIK", "", "", "NAVY"),
      com.example.data.model.ScheduleLesson("SAL", 3, "vatandaşlık", "", "", "NAVY"),
      com.example.data.model.ScheduleLesson("ÇAR", 2, "MATEMATİK", "", "", "AMBER")
    )

    // When teacher changes one "vatandaşlık" or "VATANDAŞLIK" to "EMERALD"
    val updatedSubject = com.example.util.TurkishTextHelper.toTurkishUpperCase("vatandaşlık")
    assertEquals("VATANDAŞLIK", updatedSubject)

    val newColor = "EMERALD"
    for (i in 0 until lessons.size) {
      if (com.example.util.TurkishTextHelper.toTurkishUpperCase(lessons[i].subjectName.trim()) == updatedSubject) {
        lessons[i] = lessons[i].copy(
          subjectName = updatedSubject,
          colorTheme = newColor
        )
      }
    }

    val vatLessons = lessons.filter { it.subjectName == "VATANDAŞLIK" }
    assertEquals(2, vatLessons.size)
    assertTrue("All VATANDAŞLIK lessons must have EMERALD color", vatLessons.all { it.colorTheme == "EMERALD" })
    assertEquals("MATEMATİK must remain untouched", "AMBER", lessons.first { it.subjectName == "MATEMATİK" }.colorTheme)
  }

  @Test
  fun testLunchDurationOptionsFrom20To90MinutesIn5MinuteSteps() {
    val options = (20..90 step 5).toList()
    assertEquals(15, options.size)
    assertEquals(20, options.first())
    assertEquals(90, options.last())
    assertEquals(listOf(20, 25, 30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90), options)
  }

  @Test
  fun testSeatingPlanSeatIdParsingAndGeneration() {
    val helper = com.example.util.SeatingPlanHelper
    val parsed = helper.parseSeatId("g1-r3-s0")
    assertNotNull(parsed)
    assertEquals(1, parsed!!.groupIndex)
    assertEquals(3, parsed.rowIndex)
    assertEquals(0, parsed.seatIndex)

    assertNull(helper.parseSeatId("invalid-seat-id"))

    val config = com.example.data.model.SeatingConfig(
      groupCount = 2,
      peoplePerRow = 2,
      rowsPerGroup = listOf(3, 2)
    )
    val frontToBackSeats = helper.generateAllSeatIdsFrontToBack(config)
    // Row 0 first across groups: g0-r0-s0, g0-r0-s1, g1-r0-s0, g1-r0-s1
    assertEquals("g0-r0-s0", frontToBackSeats[0])
    assertEquals("g0-r0-s1", frontToBackSeats[1])
    assertEquals("g1-r0-s0", frontToBackSeats[2])
    assertEquals("g1-r0-s1", frontToBackSeats[3])

    // Total seats: (3 * 2) + (2 * 2) = 10
    assertEquals(10, frontToBackSeats.size)
    assertEquals(10, config.totalSeats)
  }

  @Test
  fun testSeatingPlanAutoAssignPriorityAndPinnedPreservation() {
    val helper = com.example.util.SeatingPlanHelper
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "Zeynep Kaya", gender = "Kız", parentInviteCode = "K9M2P7XZ"),
      com.example.data.model.Student(id = "s2", studentNumber = "102", fullName = "Ahmet Yılmaz", gender = "Erkek", parentInviteCode = "A8B3C4D5"),
      com.example.data.model.Student(id = "s3", studentNumber = "103", fullName = "Elif Demir", gender = "Kız", parentInviteCode = "E7F6G5H4"),
      com.example.data.model.Student(id = "s4", studentNumber = "104", fullName = "Can Aksoy", gender = "Erkek", parentInviteCode = "J3K2L1M9")
    )

    val config = com.example.data.model.SeatingConfig(
      groupCount = 2,
      peoplePerRow = 2,
      rowsPerGroup = listOf(2, 2)
    )

    // Pin student s2 to back seat "g0-r1-s0"
    // Set student s4 with glasses/attention priority (👓)
    val initialState = com.example.data.model.SeatingPlanState(
      config = config,
      assignments = mapOf("g0-r1-s0" to "s2"),
      pinnedStudents = setOf("s2"),
      priorityStudents = setOf("s4")
    )

    val assignedState = helper.autoAssignSeats(
      students = students,
      currentState = initialState,
      mode = com.example.data.model.SeatingPlacementMode.PRIORITY_FRONT
    )

    // Pinned student s2 MUST remain at "g0-r1-s0"
    assertEquals("s2", assignedState.assignments["g0-r1-s0"])

    // Priority student s4 MUST be seated in row 0 (front row: g0-r0-s0, g0-r0-s1, g1-r0-s0, or g1-r0-s1)
    val s4Seat = assignedState.assignments.entries.first { it.value == "s4" }.key
    val s4Info = helper.parseSeatId(s4Seat)!!
    assertEquals("Priority student s4 must be placed in row 0", 0, s4Info.rowIndex)

    // Swap test
    val swappedAssignments = helper.swapSeats(assignedState.assignments, "g0-r0-s0", "g1-r0-s0")
    assertEquals(assignedState.assignments["g0-r0-s0"], swappedAssignments["g1-r0-s0"])
    assertEquals(assignedState.assignments["g1-r0-s0"], swappedAssignments["g0-r0-s0"])
  }

  @Test
  fun testGroupMakerMathModes() {
    val helper = com.example.util.GroupMakerHelper
    val configCount = com.example.data.model.GroupDistributionConfig(
      mode = com.example.data.model.GroupDistributionMode.BY_GROUP_COUNT,
      targetGroupCount = 4
    )
    assertEquals(4, helper.calculateGroupCount(24, configCount))

    val configPerGroup = com.example.data.model.GroupDistributionConfig(
      mode = com.example.data.model.GroupDistributionMode.BY_STUDENTS_PER_GROUP,
      targetStudentsPerGroup = 5
    )
    // 24 students / 5 = ceil(4.8) = 5 groups
    assertEquals(5, helper.calculateGroupCount(24, configPerGroup))
  }

  @Test
  fun testGroupMakerGenderBalancingAlgorithm() {
    val helper = com.example.util.GroupMakerHelper
    val students = mutableListOf<com.example.data.model.Student>()
    // 6 Erkek, 6 Kız -> Toplam 12 öğrenci
    for (i in 1..6) {
      students.add(com.example.data.model.Student(id = "b$i", studentNumber = "10$i", fullName = "Erkek $i", gender = "ERKEK"))
      students.add(com.example.data.model.Student(id = "g$i", studentNumber = "20$i", fullName = "Kız $i", gender = "KIZ"))
    }

    val config = com.example.data.model.GroupDistributionConfig(
      mode = com.example.data.model.GroupDistributionMode.BY_GROUP_COUNT,
      targetGroupCount = 3,
      balanceGender = true
    )

    val (groups, unassigned) = helper.distributeStudents(students, config)
    assertEquals(3, groups.size)
    assertTrue("No students should remain unassigned", unassigned.isEmpty())

    // Her grupta tam olarak 4 öğrenci (2 Erkek, 2 Kız) olmalıdır!
    groups.forEach { group ->
      assertEquals(4, group.studentIds.size)
      val members = students.filter { group.studentIds.contains(it.id) }
      val boys = members.count { it.gender == "ERKEK" }
      val girls = members.count { it.gender == "KIZ" }
      assertEquals("Each group must have exactly 2 boys", 2, boys)
      assertEquals("Each group must have exactly 2 girls", 2, girls)
    }
  }

  @Test
  fun testGroupMakerSwapMoveAndLeader() {
    val helper = com.example.util.GroupMakerHelper
    val group1 = com.example.data.model.GroupTeam(id = "g1", name = "Kartallar", studentIds = listOf("s1", "s2"), leaderStudentId = "s1")
    val group2 = com.example.data.model.GroupTeam(id = "g2", name = "Yıldızlar", studentIds = listOf("s3", "s4"))

    val initialGroups = listOf(group1, group2)

    // Swap s1 and s3
    val swapped = helper.swapStudents(initialGroups, "s1", "s3")
    val updatedG1 = swapped.first { it.id == "g1" }
    val updatedG2 = swapped.first { it.id == "g2" }

    assertTrue("g1 must contain s3", updatedG1.studentIds.contains("s3"))
    assertTrue("g2 must contain s1", updatedG2.studentIds.contains("s1"))
    assertEquals("Leader of g1 should now be s3", "s3", updatedG1.leaderStudentId)

    // Move s4 from g2 to g1
    val (movedGroups, unassigned) = helper.moveStudentToGroup(swapped, emptyList(), "s4", "g1")
    assertEquals(3, movedGroups.first { it.id == "g1" }.studentIds.size)
    assertEquals(1, movedGroups.first { it.id == "g2" }.studentIds.size)
    assertTrue(unassigned.isEmpty())
  }

  @Test
  fun testStandardShareTexts() {
    val classRoom = com.example.data.model.ClassRoom(
      id = "c1",
      cityName = "Ankara",
      districtName = "Çankaya",
      schoolName = "Atatürk İlkokulu",
      gradeLevel = 3,
      section = "A",
      teacherName = "Ahmet Öğretmen"
    )
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "Ali Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "102", fullName = "Ayşe Demir", gender = "Kız")
    )

    // Class list share text
    val classListText = com.example.util.ExcelPdfHelper.generateClassListShareText(classRoom, students)
    assertTrue(classListText.contains("Atatürk İlkokulu"))
    assertTrue(classListText.contains("Ali Kaya"))
    assertTrue(classListText.contains("Ayşe Demir"))
    assertTrue(classListText.contains("Toplam: 2 Öğrenci"))

    // Schedule share text
    val config = com.example.data.model.ScheduleConfig(dailyLessonCount = 2, firstLessonStartTime = "09:00", lessonDurationMinutes = 40)
    val lessons = listOf(
      com.example.data.model.ScheduleLesson(dayOfWeek = "PZT", lessonIndex = 1, subjectName = "Türkçe"),
      com.example.data.model.ScheduleLesson(dayOfWeek = "PZT", lessonIndex = 2, subjectName = "Matematik")
    )
    val scheduleText = com.example.util.ExcelPdfHelper.generateWeeklyScheduleShareText(classRoom, config, lessons)
    assertTrue(scheduleText.contains("Haftalık Ders Programı"))
    assertTrue(scheduleText.contains("PAZARTESİ"))
    assertTrue(scheduleText.contains("Türkçe"))
    assertTrue(scheduleText.contains("Matematik"))

    // Seating plan share text
    val seatingState = com.example.data.model.SeatingPlanState(
      config = com.example.data.model.SeatingConfig(groupCount = 2, peoplePerRow = 2, rowsPerGroup = listOf(2, 2)),
      assignments = mapOf("g0-r0-s0" to "s1", "g0-r0-s1" to "s2")
    )
    val seatingText = com.example.util.ExcelPdfHelper.generateSeatingPlanShareText(classRoom, seatingState, students)
    assertTrue(seatingText.contains("Sınıf Oturma Planı"))
    assertTrue(seatingText.contains("Ali Kaya"))
    assertTrue(seatingText.contains("Ayşe Demir"))
  }

  @Test
  fun testTeacherRoomDocumentShareTexts() {
    val classRoom = com.example.data.model.ClassRoom(
      id = "c1",
      cityName = "Ankara",
      districtName = "Çankaya",
      schoolName = "Atatürk İlkokulu",
      gradeLevel = 3,
      section = "A",
      teacherName = "Ahmet Öğretmen"
    )
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "Ali Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "102", fullName = "Ayşe Demir", gender = "Kız")
    )

    // 1. Zümre Toplantısı
    val zumreState = com.example.util.ZumreToplantiState(
      academicYear = "2026-2027",
      semester = "1. Dönem Başı",
      subjectName = "Sınıf Öğretmenleri Zümresi"
    )
    val zumreText = com.example.util.TeacherDocumentHelper.generateZumreShareText(classRoom, zumreState)
    assertTrue(zumreText.contains("Atatürk İlkokulu"))
    assertTrue(zumreText.contains("2026-2027"))
    assertTrue(zumreText.contains("GÜNDEM MADDELERİ"))
    assertTrue(zumreText.contains("ALINAN KARARLAR"))

    // 2. Veli Toplantısı
    val veliState = com.example.util.VeliToplantiState(
      termName = "1. Dönem 1. Olağan Veli Toplantısı"
    )
    val veliText = com.example.util.TeacherDocumentHelper.generateVeliToplantiShareText(classRoom, veliState, students)
    assertTrue(veliText.contains("3/A"))
    assertTrue(veliText.contains("TOPLANTI GÜNDEMİ"))
    assertTrue(veliText.contains("Kayıtlı Öğrenci Sayısı: 2"))

    // 3. Sosyal Kulüp
    val kulupState = com.example.util.SosyalKulupState(
      clubName = "Kütüphanecilik ve Okuma Kulübü",
      advisorTeacher = "Ahmet Öğretmen"
    )
    val kulupText = com.example.util.TeacherDocumentHelper.generateSosyalKulupShareText(classRoom, kulupState)
    assertTrue(kulupText.contains("KÜTÜPHANECİLİK VE OKUMA KULÜBÜ"))
    assertTrue(kulupText.contains("Danışman Öğretmen: Ahmet Öğretmen"))
    assertTrue(kulupText.contains("YILLIK ÇALIŞMA TAKVİMİ"))

    // 4. Okul Gezisi
    val geziState = com.example.util.OkulGeziState(
      destination = "Anıtkabir Gezisi",
      purpose = "Millî Tarih Bilinci"
    )
    val geziText = com.example.util.TeacherDocumentHelper.generateOkulGeziShareText(classRoom, geziState, 25)
    assertTrue(geziText.contains("Anıtkabir Gezisi"))
    assertTrue(geziText.contains("Katılacak Öğrenci Sayısı: 25"))
    assertTrue(geziText.contains("veli muvafakat belgesini"))

    // 5. Dilekçe
    val dilekceState = com.example.util.DilekceState(
      subject = "Mazeret İzni"
    )
    val dilekceText = com.example.util.TeacherDocumentHelper.generateDilekceShareText(classRoom, dilekceState)
    assertTrue(dilekceText.contains("ATATÜRK İLKOKULU MÜDÜRLÜĞÜNE"))
    assertTrue(dilekceText.contains("Ahmet Öğretmen"))
    assertTrue(dilekceText.contains("Mazeret İzni"))
  }

  @Test
  fun testStarRewardCategoriesAndCalculation() {
    val categories = com.example.data.model.StarCategory.ALL_CATEGORIES
    assertEquals(17, categories.size)

    val academic = categories.filter { it.isAcademic }
    assertEquals(9, academic.size)

    val values = categories.filter { !it.isAcademic }
    assertEquals(8, values.size)

    val records = listOf(
      com.example.data.model.StarRewardRecord(
        id = "1",
        classId = "class_1",
        studentId = "std_1",
        studentName = "Ali Veli",
        studentNumber = "101",
        categoryId = "matematik",
        categoryName = "Matematik",
        starCount = 5,
        note = "Problem çözümü"
      ),
      com.example.data.model.StarRewardRecord(
        id = "2",
        classId = "class_1",
        studentId = "std_1",
        studentName = "Ali Veli",
        studentNumber = "101",
        categoryId = "matematik",
        categoryName = "Matematik",
        starCount = 5,
        note = "Problem çözümü (Şanslı Öğrenci Ödülü 👑)",
        isLuckyBonus = true
      ),
      com.example.data.model.StarRewardRecord(
        id = "3",
        classId = "class_1",
        studentId = "std_2",
        studentName = "Ayşe Fatma",
        studentNumber = "102",
        categoryId = "turkce",
        categoryName = "Türkçe",
        starCount = 3,
        note = "Şiir okuma"
      )
    )

    assertEquals(10, com.example.data.repository.StarRewardPersistenceHelper.getStudentTotalStars(records, "std_1"))
    assertEquals(3, com.example.data.repository.StarRewardPersistenceHelper.getStudentTotalStars(records, "std_2"))
    assertEquals(0, com.example.data.repository.StarRewardPersistenceHelper.getStudentTotalStars(records, "std_3"))
  }

  @Test
  fun testAppUpdateNotificationConfiguration() {
    assertEquals("biriz_update_notifications", com.example.util.AppUpdateNotificationHelper.CHANNEL_ID)
    assertEquals(2026, com.example.util.AppUpdateNotificationHelper.NOTIFICATION_ID)
    assertEquals("extra_open_update_dialog", com.example.util.AppUpdateNotificationHelper.EXTRA_OPEN_UPDATE_DIALOG)

    val updateInfo = com.example.util.UpdateInfo(
      isUpdateAvailable = true,
      currentVersionName = "1.0.0",
      currentVersionCode = 1000,
      latestVersionName = "1.0.1",
      latestVersionCode = 1001,
      downloadUrl = "https://github.com/test/repo/releases/download/v1.0.1/Biriz.apk",
      releaseNotes = "Hata düzeltmeleri ve yeni bildirim özellikleri."
    )
    assertTrue("Update must be marked available", updateInfo.isUpdateAvailable)
    assertEquals("1.0.1", updateInfo.latestVersionName)
    assertTrue("Download URL must point to apk", updateInfo.downloadUrl.endsWith(".apk"))
  }

  @Test
  fun testNotificationTypeAppUpdateAndAutoDismissLogic() {
    val notif = com.example.data.model.BirizNotification(
      id = "update_1001",
      title = "🚀 Yeni Güncelleme Yayında! (v1.0.1)",
      message = "Yüklemek için dokunun.",
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "APP_UPDATE"
    )
    assertEquals(com.example.data.model.NotificationType.APP_UPDATE, notif.type)

    val notifications = listOf(
      notif,
      com.example.data.model.BirizNotification("msg_1", "Mesaj", "Veli mesajı", type = com.example.data.model.NotificationType.MESSAGE, targetSubPageName = "ILETISIM_MESAJLAR")
    )

    // User clicks / reads the update notification: it should be removed from the list
    val updatedNotifications = notifications.filterNot { it.id == "update_1001" }
    assertEquals(1, updatedNotifications.size)
    assertFalse(updatedNotifications.any { it.id == "update_1001" })
  }

  @Test
  fun testAllClassStarRankingOrderDescending() {
    val students = listOf(
      com.example.data.model.Student("s1", "10", "Ayşe Ceylan", "Kız"),
      com.example.data.model.Student("s2", "25", "Mehmet Kaya", "Erkek"),
      com.example.data.model.Student("s3", "5", "Zeynep Demir", "Kız")
    )
    val starMap = mapOf("s1" to 15, "s2" to 20, "s3" to 15)

    val sorted = students.sortedWith { a, b ->
      val starA = starMap[a.id] ?: 0
      val starB = starMap[b.id] ?: 0
      if (starA != starB) {
        starB.compareTo(starA)
      } else {
        (a.studentNumber.toIntOrNull() ?: 0).compareTo(b.studentNumber.toIntOrNull() ?: 0)
      }
    }

    // Mehmet has 20 stars (Rank 1)
    assertEquals("s2", sorted[0].id)
    assertEquals("Mehmet Kaya", sorted[0].fullName)

    // s3 (no 5) and s1 (no 10) both have 15 stars -> s3 comes first because of student number 5 < 10
    assertEquals("s3", sorted[1].id)
    assertEquals("s1", sorted[2].id)
  }

  @Test
  fun testTimerModesAndFormatting() {
    val modes = com.example.ui.screens.TimerClassroomMode.values()
    assertEquals(4, modes.size)

    // Verify Quick mode defaults
    val quick = com.example.ui.screens.TimerClassroomMode.QUICK
    assertEquals(5, quick.defaultMinutes)
    assertEquals("Hızlı Sayaç", quick.title)
    assertTrue(quick.presetMinutes.contains(5))

    // Verify Exam mode defaults
    val exam = com.example.ui.screens.TimerClassroomMode.EXAM
    assertEquals(30, exam.defaultMinutes)
    assertEquals("Sınav Sayacı", exam.title)
    assertTrue(exam.presetMinutes.contains(40))

    // Formatting check
    val time300Sec = 300
    val m = time300Sec / 60
    val s = time300Sec % 60
    val formatted = String.format(java.util.Locale.US, "%02d:%02d", m, s)
    assertEquals("05:00", formatted)

    // Over an hour formatting check
    val time3665Sec = 3665
    val hours = time3665Sec / 3600
    val mins = (time3665Sec % 3600) / 60
    val secs = time3665Sec % 60
    val formattedLong = String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, mins, secs)
    assertEquals("01:01:05", formattedLong)
  }

  @Test
  fun testSmartRegistrationNumberAssignment() {
    val helper = com.example.util.LibraryPersistenceHelper

    // 1. Empty list -> 1
    assertEquals(1, helper.findNextAvailableRegistrationNo(emptyList()))

    // 2. Sequential list [1, 2, 3] -> 4
    val seqBooks = listOf(
      com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Kitap 1"),
      com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Kitap 2"),
      com.example.data.model.Book(id = "b3", registrationNo = 3, name = "Kitap 3")
    )
    assertEquals(4, helper.findNextAvailableRegistrationNo(seqBooks))

    // 3. Gap inside [1, 2, 4] -> 3 (fills first hole)
    val gapBooks = listOf(
      com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Kitap 1"),
      com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Kitap 2"),
      com.example.data.model.Book(id = "b4", registrationNo = 4, name = "Kitap 4")
    )
    assertEquals(3, helper.findNextAvailableRegistrationNo(gapBooks))

    // 4. Missing #1 [2, 3, 5] -> 1
    val missingOne = listOf(
      com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Kitap 2"),
      com.example.data.model.Book(id = "b3", registrationNo = 3, name = "Kitap 3"),
      com.example.data.model.Book(id = "b5", registrationNo = 5, name = "Kitap 5")
    )
    assertEquals(1, helper.findNextAvailableRegistrationNo(missingOne))
  }

  @Test
  fun testDuplicateBookNameDetection() {
    val helper = com.example.util.LibraryPersistenceHelper
    val existing = listOf(
      com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Küçük Prens"),
      com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Şeker Portakalı")
    )

    // Exact match
    assertTrue(helper.isBookNameDuplicate(existing, "Küçük Prens"))
    // Case-insensitive match
    assertTrue(helper.isBookNameDuplicate(existing, "küçük prens"))
    // Extra spaces
    assertTrue(helper.isBookNameDuplicate(existing, "  Küçük Prens  "))
    // Different book
    assertFalse(helper.isBookNameDuplicate(existing, "Sol Ayağım"))
    // Same book edit (excludeCurrentBookId)
    assertFalse(helper.isBookNameDuplicate(existing, "Küçük Prens", excludeCurrentBookId = "b1"))
  }

  @Test
  fun testReadingStarCalculation() {
    val helper = com.example.util.LibraryPersistenceHelper

    // 0 pages -> minimum 1 star
    assertEquals(1, helper.calculateReadingStars(0))
    // Under 10 pages -> 1 star
    assertEquals(1, helper.calculateReadingStars(9))
    // 10 pages -> 1 star
    assertEquals(1, helper.calculateReadingStars(10))
    // 11 pages -> 2 stars (tavan yuvarlama)
    assertEquals(2, helper.calculateReadingStars(11))
    // 21 pages -> 3 stars
    assertEquals(3, helper.calculateReadingStars(21))
    // 35 pages -> 4 stars
    assertEquals(4, helper.calculateReadingStars(35))
    // 45 pages -> 5 stars
    assertEquals(5, helper.calculateReadingStars(45))
    // 120 pages -> 12 stars
    assertEquals(12, helper.calculateReadingStars(120))
  }

  @Test
  fun testReadingAnalyticsKPIs() {
    val records = listOf(
      com.example.data.model.ReadingRecord(
        id = "r1",
        bookId = "b1",
        bookName = "Kitap A",
        pageCount = 60,
        studentId = "s1",
        studentName = "Ahmet",
        startDate = 1730419200000L,
        endDate = 1730592000000L
      ),
      com.example.data.model.ReadingRecord(
        id = "r2",
        bookId = "b2",
        bookName = "Kitap B",
        pageCount = 140,
        studentId = "s2",
        studentName = "Ayşe",
        startDate = 1730419200000L,
        endDate = 1730764800000L
      )
    )

    val totalBooks = records.size
    val totalPages = records.sumOf { it.pageCount }
    val starsSum = records.sumOf { com.example.util.LibraryPersistenceHelper.calculateReadingStars(it.pageCount) }

    assertEquals(2, totalBooks)
    assertEquals(200, totalPages)
    assertEquals(6 + 14, starsSum)
  }

  @Test
  fun testCascadeBookDeletionLogic() {
    val bookA = com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Küçük Prens", pageCount = 96)
    val bookB = com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Momo", pageCount = 304)

    val readingRecords = listOf(
      com.example.data.model.ReadingRecord(id = "r1", bookId = "b1", bookName = "Küçük Prens", pageCount = 96, studentId = "s1", studentName = "Ahmet", startDate = 0L, endDate = 1000L, earnedStars = 10),
      com.example.data.model.ReadingRecord(id = "r2", bookId = "b2", bookName = "Momo", pageCount = 304, studentId = "s2", studentName = "Ayşe", startDate = 0L, endDate = 2000L, earnedStars = 31),
      com.example.data.model.ReadingRecord(id = "r3", bookId = "b1", bookName = "Küçük Prens", pageCount = 96, studentId = "s3", studentName = "Ali", startDate = 0L, endDate = 3000L, earnedStars = 10)
    )

    val remainingRecords = readingRecords.filter { it.bookId != bookA.id }
    val deletedRecords = readingRecords.filter { it.bookId == bookA.id }
    val revokedStars = deletedRecords.sumOf { it.earnedStars }

    assertEquals(1, remainingRecords.size)
    assertEquals("Momo", remainingRecords[0].bookName)
    assertEquals(2, deletedRecords.size)
    assertEquals(20, revokedStars)
  }

  @Test
  fun testTournamentSmallestPowerOfTwo() {
    val engine = com.example.util.TournamentEngine
    assertEquals(2, engine.findSmallestPowerOfTwo(2))
    assertEquals(4, engine.findSmallestPowerOfTwo(3))
    assertEquals(4, engine.findSmallestPowerOfTwo(4))
    assertEquals(8, engine.findSmallestPowerOfTwo(5))
    assertEquals(8, engine.findSmallestPowerOfTwo(8))
    assertEquals(16, engine.findSmallestPowerOfTwo(9))
    assertEquals(16, engine.findSmallestPowerOfTwo(16))
    assertEquals(32, engine.findSmallestPowerOfTwo(17))
  }

  @Test
  fun testTournamentKnockoutFixtureWithBays() {
    val engine = com.example.util.TournamentEngine
    val participants = (1..5).map {
      Pair("s$it", "Öğrenci $it")
    }

    val matches = engine.generateKnockoutFixture(
      tournamentId = "t1",
      participants = participants,
      isDoubleMatch = false
    )

    // With 5 players:
    // 1 match in R1 (Ön eleme) between 2 players.
    // 2 matches in R2 (Yarı Final).
    // 2 matches in R3 (1 Bronz Madalya / 3.lük maçı + 1 Şampiyonluk Finali) = 5 matches!
    assertEquals(5, matches.size)
    val r1Matches = matches.filter { it.round == 1 }
    assertEquals(1, r1Matches.size)
    assertTrue(matches.any { it.isThirdPlaceMatch })
  }

  @Test
  fun testTournamentRoundRobinBergerRotation() {
    val engine = com.example.util.TournamentEngine
    val participants = (1..4).map {
      Pair("s$it", "Öğrenci $it")
    }

    // Tek maçlı lig
    val singleMatches = engine.generateRoundRobinFixture(
      tournamentId = "t2",
      participants = participants,
      isDoubleMatch = false
    )

    // 4 players: 3 rounds, 2 matches per round = 6 matches
    assertEquals(6, singleMatches.size)
    assertEquals(3, singleMatches.map { it.round }.distinct().size)

    // Çift maçlı lig (rövanşlı)
    val doubleMatches = engine.generateRoundRobinFixture(
      tournamentId = "t2_double",
      participants = participants,
      isDoubleMatch = true
    )
    assertEquals(12, doubleMatches.size)
    assertEquals(6, doubleMatches.map { it.round }.distinct().size)
  }

  @Test
  fun testTournamentStandingsOrdering() {
    val engine = com.example.util.TournamentEngine
    val participants = listOf(
      Pair("s1", "Ali"),
      Pair("s2", "Barış"),
      Pair("s3", "Can")
    )

    // Barış: 1 Win, +3 averaj
    // Ali: 1 Win, +1 averaj
    // Can: 2 Defeats
    val matches = listOf(
      com.example.data.model.TournamentMatch(
        id = "m1",
        tournamentId = "t_test",
        round = 1,
        matchCode = "M1",
        player1Id = "s2",
        player1Name = "Barış",
        player2Id = "s3",
        player2Name = "Can",
        score1 = 4,
        score2 = 1,
        winnerId = "s2",
        status = "completed"
      ),
      com.example.data.model.TournamentMatch(
        id = "m2",
        tournamentId = "t_test",
        round = 2,
        matchCode = "M2",
        player1Id = "s1",
        player1Name = "Ali",
        player2Id = "s3",
        player2Name = "Can",
        score1 = 2,
        score2 = 1,
        winnerId = "s1",
        status = "completed"
      )
    )

    val standings = engine.calculateStandings(participants, matches)
    assertEquals(3, standings.size)

    // Barış must be 1st (+3 goal diff vs +1 for Ali)
    assertEquals("s2", standings[0].playerId)
    assertEquals(3, standings[0].points)
    assertEquals(3, standings[0].goalDiff)

    // Ali must be 2nd
    assertEquals("s1", standings[1].playerId)
    assertEquals(3, standings[1].points)
    assertEquals(1, standings[1].goalDiff)

    // Can must be 3rd
    assertEquals("s3", standings[2].playerId)
    assertEquals(0, standings[2].points)
  }

  @Test
  fun testDoubleMatchTieBreakerDetection() {
    val engine = com.example.util.TournamentEngine
    val tournament = com.example.data.model.Tournament(
      id = "t_tb",
      classRoomId = "c1",
      name = "Futbol Turnuvası",
      matchType = com.example.data.model.TournamentMatchType.CIFT_MAC,
      winnerSelectionMethod = com.example.data.model.WinnerSelectionMethod.SCORE
    )

    val leg1 = com.example.data.model.TournamentMatch(
      id = "m1",
      tournamentId = "t_tb",
      round = 1,
      matchCode = "P1-1",
      player1Id = "s1",
      player1Name = "Ali",
      player2Id = "s2",
      player2Name = "Veli",
      score1 = 2,
      score2 = 0,
      winnerId = "s1",
      isDoubleMatch = true,
      pairCode = "PAIR-P1",
      status = "completed"
    )

    val leg2Tied = com.example.data.model.TournamentMatch(
      id = "m2",
      tournamentId = "t_tb",
      round = 2,
      matchCode = "P1-2",
      player1Id = "s2",
      player1Name = "Veli",
      player2Id = "s1",
      player2Name = "Ali",
      score1 = 2,
      score2 = 0,
      winnerId = "s2",
      isDoubleMatch = true,
      pairCode = "PAIR-P1",
      status = "completed"
    )

    // Both won 1 game, aggregate 2-2 -> Needs tie-breaker!
    val tieBreaker = engine.checkDoubleMatchTieBreaker(tournament, listOf(leg1, leg2Tied), leg2Tied)
    assertNotNull(tieBreaker)
    assertTrue(tieBreaker!!.isTieBreaker)

    val leg2NotTied = com.example.data.model.TournamentMatch(
      id = "m3",
      tournamentId = "t_tb",
      round = 2,
      matchCode = "P1-2",
      player1Id = "s2",
      player1Name = "Veli",
      player2Id = "s1",
      player2Name = "Ali",
      score1 = 1,
      score2 = 0,
      winnerId = "s2",
      isDoubleMatch = true,
      pairCode = "PAIR-P1",
      status = "completed"
    )

    // Aggregate: Ali 2 - 1 Veli -> Ali wins, no tie-breaker needed!
    val noTieBreaker = engine.checkDoubleMatchTieBreaker(tournament, listOf(leg1, leg2NotTied), leg2NotTied)
    assertNull(noTieBreaker)
  }

  @Test
  fun testKnockoutAdvancementWithDecidingMatchAndThirdPlace() {
    val engine = com.example.util.TournamentEngine
    val tournament = com.example.data.model.Tournament(
      id = "t_ko",
      classRoomId = "c1",
      name = "Satranç",
      type = com.example.data.model.TournamentType.ELEME,
      matchType = com.example.data.model.TournamentMatchType.TEK_MAC,
      winnerSelectionMethod = com.example.data.model.WinnerSelectionMethod.WINNER
    )

    val participants = listOf(
      Pair("s1", "Ahmet"),
      Pair("s2", "Mehmet"),
      Pair("s3", "Ayşe"),
      Pair("s4", "Fatma")
    )

    val matches = engine.generateKnockoutFixture(
      tournamentId = "t_ko",
      participants = participants,
      isDoubleMatch = false
    )

    // 4 participants -> 2 Semis (R1), 1 3rd place match (R2), 1 Final (R2) = 4 matches
    assertEquals(4, matches.size)
    val thirdPlaceMatch = matches.find { it.isThirdPlaceMatch }
    assertNotNull(thirdPlaceMatch)

    // Complete semi-finals
    val s1Match = matches.find { it.matchCode == "R1-M1" }!!
    val s2Match = matches.find { it.matchCode == "R1-M2" }!!

    val completedS1 = s1Match.copy(
      status = "completed",
      winnerId = s1Match.player2Id // player 2 wins, player 1 loses
    )
    val completedS2 = s2Match.copy(
      status = "completed",
      winnerId = s2Match.player1Id // player 1 wins, player 2 loses
    )

    val matchesWithSemis = matches.map {
      when (it.id) {
        completedS1.id -> completedS1
        completedS2.id -> completedS2
        else -> it
      }
    }

    val synced = engine.syncKnockoutTree(matchesWithSemis, tournament.winnerSelectionMethod)

    // Check Final: Winners of semi-finals advanced!
    val finalMatch = synced.find { it.round == 2 && !it.isThirdPlaceMatch }!!
    assertEquals(completedS1.player2Id, finalMatch.player1Id)
    assertEquals(completedS2.player1Id, finalMatch.player2Id)

    // Check 3rd place match: Losers of semi-finals placed!
    val syncedThird = synced.find { it.isThirdPlaceMatch }!!
    assertEquals(completedS1.player1Id, syncedThird.player1Id)
    assertEquals(completedS2.player2Id, syncedThird.player2Id)
  }

  @Test
  fun testPodiumChampionshipAndThirdPlaceTieBreakers() {
    val engine = com.example.util.TournamentEngine
    val tournament = com.example.data.model.Tournament(
      id = "t_mangala",
      classRoomId = "c1",
      name = "Mangala Turnuvası",
      type = com.example.data.model.TournamentType.ELEME,
      matchType = com.example.data.model.TournamentMatchType.CIFT_MAC,
      winnerSelectionMethod = com.example.data.model.WinnerSelectionMethod.WINNER,
      participants = listOf("p_elif", "p_defne", "p_aras", "p_gunes")
    )

    // User scenario:
    // Final matches (Round 5):
    // R5-M1 (Elif vs Defne) -> Elif wins
    // R5-M1-R (Defne vs Elif) -> Defne wins
    // PAIR-R5-M1-T (Tie-Breaker: Elif vs Defne) -> Elif wins!
    val finalM1 = com.example.data.model.TournamentMatch(
      id = "m_f1",
      tournamentId = tournament.id,
      round = 5,
      player1Id = "p_elif",
      player2Id = "p_defne",
      player1Name = "ELİF YAZICI",
      player2Name = "DEFNE YARAMIŞ",
      matchCode = "R5-M1",
      isDoubleMatch = true,
      pairCode = "PAIR-R5-M1",
      isThirdPlaceMatch = false,
      status = "completed",
      winnerId = "p_elif",
      stage = "knockout"
    )
    val finalM2 = com.example.data.model.TournamentMatch(
      id = "m_f2",
      tournamentId = tournament.id,
      round = 5,
      player1Id = "p_defne",
      player2Id = "p_elif",
      player1Name = "DEFNE YARAMIŞ",
      player2Name = "ELİF YAZICI",
      matchCode = "R5-M1-R",
      isDoubleMatch = true,
      pairCode = "PAIR-R5-M1",
      isThirdPlaceMatch = false,
      status = "completed",
      winnerId = "p_defne",
      stage = "knockout"
    )
    val finalTieBreaker = com.example.data.model.TournamentMatch(
      id = "m_f_t",
      tournamentId = tournament.id,
      round = 5,
      player1Id = "p_elif",
      player2Id = "p_defne",
      player1Name = "ELİF YAZICI",
      player2Name = "DEFNE YARAMIŞ",
      matchCode = "PAIR-R5-M1-T",
      isDoubleMatch = true,
      pairCode = "PAIR-R5-M1",
      isTieBreaker = true,
      isThirdPlaceMatch = false,
      status = "completed",
      winnerId = "p_elif",
      stage = "knockout"
    )

    // 3.lük matches (Round 5):
    // R5-M-3RD (Güneş vs Aras) -> Güneş wins
    // R5-M-3RD-R (Aras vs Güneş) -> Aras wins
    // PAIR-R5-M-3RD-T (Tie-Breaker: Aras vs Güneş) -> Aras wins!
    val thirdM1 = com.example.data.model.TournamentMatch(
      id = "m_3_1",
      tournamentId = tournament.id,
      round = 5,
      player1Id = "p_gunes",
      player2Id = "p_aras",
      player1Name = "GÜNEŞ DEMİR",
      player2Name = "ARAS GÖKKAYA",
      matchCode = "R5-M-3RD",
      isDoubleMatch = true,
      pairCode = "PAIR-R5-M-3RD",
      isThirdPlaceMatch = true,
      status = "completed",
      winnerId = "p_gunes",
      stage = "knockout"
    )
    val thirdM2 = com.example.data.model.TournamentMatch(
      id = "m_3_2",
      tournamentId = tournament.id,
      round = 5,
      player1Id = "p_aras",
      player2Id = "p_gunes",
      player1Name = "ARAS GÖKKAYA",
      player2Name = "GÜNEŞ DEMİR",
      matchCode = "R5-M-3RD-R",
      isDoubleMatch = true,
      pairCode = "PAIR-R5-M-3RD",
      isThirdPlaceMatch = true,
      status = "completed",
      winnerId = "p_aras",
      stage = "knockout"
    )
    val thirdTieBreaker = com.example.data.model.TournamentMatch(
      id = "m_3_t",
      tournamentId = tournament.id,
      round = 5,
      player1Id = "p_aras",
      player2Id = "p_gunes",
      player1Name = "ARAS GÖKKAYA",
      player2Name = "GÜNEŞ DEMİR",
      matchCode = "PAIR-R5-M-3RD-T",
      isDoubleMatch = true,
      pairCode = "PAIR-R5-M-3RD",
      isTieBreaker = true,
      isThirdPlaceMatch = true,
      status = "completed",
      winnerId = "p_aras",
      stage = "knockout"
    )

    val allMatches = listOf(thirdTieBreaker, thirdM2, thirdM1, finalTieBreaker, finalM2, finalM1)

    val podium = engine.determinePodium(tournament, allMatches, emptyList())

    // 1. Şampiyon: Final maçı galibi ELİF YAZICI olmalıdır!
    assertNotNull(podium.first)
    assertEquals("p_elif", podium.first!!.first)
    assertEquals("ELİF YAZICI", podium.first!!.second)

    // 2. İkinci: Final maçı mağlubu DEFNE YARAMIŞ olmalıdır!
    assertNotNull(podium.second)
    assertEquals("p_defne", podium.second!!.first)
    assertEquals("DEFNE YARAMIŞ", podium.second!!.second)

    // 3. Üçüncü: 3.lük maçı galibi ARAS GÖKKAYA olmalıdır!
    assertNotNull(podium.third)
    assertEquals("p_aras", podium.third!!.first)
    assertEquals("ARAS GÖKKAYA", podium.third!!.second)

    // GÜNEŞ DEMİR (3.lük maçı kaybedeni) kürsüde OLMAMALIDIR!
    val podiumIds = listOf(podium.first?.first, podium.second?.first, podium.third?.first)
    assertFalse(podiumIds.contains("p_gunes"))
  }

  @Test
  fun testPreviousRoundsLockedWhenSubsequentRoundPlayed() {
    val engine = com.example.util.TournamentEngine
    val mR1_1 = com.example.data.model.TournamentMatch(
      id = "r1_m1",
      tournamentId = "t1",
      round = 1,
      player1Id = "p1",
      player2Id = "p2",
      matchCode = "R1-M1",
      status = "completed",
      stage = "knockout"
    )
    val mR1_2 = com.example.data.model.TournamentMatch(
      id = "r1_m2",
      tournamentId = "t1",
      round = 1,
      player1Id = "p3",
      player2Id = "p4",
      matchCode = "R1-M2",
      status = "completed",
      stage = "knockout"
    )
    val mR2_1 = com.example.data.model.TournamentMatch(
      id = "r2_m1",
      tournamentId = "t1",
      round = 2,
      player1Id = "p1",
      player2Id = "p3",
      matchCode = "R2-M1",
      status = "pending",
      stage = "knockout"
    )

    // Henüz 2. turda hiçbir maç tamamlanmadı -> 1. tur maçları KİLİTLİ DEĞİLDİR
    assertFalse(engine.isMatchLocked(mR1_1, listOf(mR1_1, mR1_2, mR2_1)))
    assertFalse(engine.isMatchLocked(mR2_1, listOf(mR1_1, mR1_2, mR2_1)))

    // 2. turda bir maç tamamlandığında -> 1. turun maçları KİLİTLENİR!
    val mR2_1_completed = mR2_1.copy(status = "completed", winnerId = "p1")
    val allWithR2Played = listOf(mR1_1, mR1_2, mR2_1_completed)

    assertTrue(engine.isMatchLocked(mR1_1, allWithR2Played))
    assertTrue(engine.isMatchLocked(mR1_2, allWithR2Played))
    // 2. turun kendisi kilitli değildir çünkü 3. tur henüz oynanmadı
    assertFalse(engine.isMatchLocked(mR2_1_completed, allWithR2Played))
  }

  @Test
  fun testParentPrivacyHelperKVKKAboluteAnonymization() {
    val privacyHelper = com.example.util.ParentPrivacyHelper
    val myChildId = "child_elif_14"
    val otherStudentId = "student_can_25"
    val linkedIds = setOf(myChildId)

    // 1. İsim maskeleme testi: Kendi çocuğu açık, diğer öğrenci "Öğrenci"
    assertEquals("Elif Yazıcı", privacyHelper.maskStudentName(myChildId, "Elif Yazıcı", linkedIds))
    assertEquals("Öğrenci", privacyHelper.maskStudentName(otherStudentId, "Can Demir", linkedIds))
    assertEquals("Öğrenci", privacyHelper.maskStudentName("", "", linkedIds))

    // 2. Numara maskeleme testi: Kendi çocuğu "14", diğer öğrenci "-"
    assertEquals("14", privacyHelper.maskStudentNumber(myChildId, "14", linkedIds))
    assertEquals("-", privacyHelper.maskStudentNumber(otherStudentId, "25", linkedIds))

    // 3. Sıralama (Standings) maskeleme testi
    val standings = listOf(
      com.example.data.model.TournamentStanding(otherStudentId, "Can Demir", 5, 5, 0, 0, 10, 0, 10, 15),
      com.example.data.model.TournamentStanding(myChildId, "Elif Yazıcı", 5, 4, 0, 1, 8, 2, 6, 12)
    )
    val maskedStandings = privacyHelper.maskStandings(standings, linkedIds)
    assertEquals("Öğrenci", maskedStandings[0].playerName)
    assertEquals("Elif Yazıcı", maskedStandings[1].playerName)

    // 4. Turnuva Maçı Eşleşme maskeleme testi
    val match = com.example.data.model.TournamentMatch(
      id = "m1",
      tournamentId = "t1",
      round = 1,
      player1Id = myChildId,
      player2Id = otherStudentId,
      player1Name = "Elif Yazıcı",
      player2Name = "Can Demir",
      matchCode = "R1-M1"
    )
    val maskedMatch = privacyHelper.maskTournamentMatch(match, linkedIds)
    assertEquals("Elif Yazıcı", maskedMatch.player1Name)
    assertEquals("Öğrenci", maskedMatch.player2Name)

    // 5. Oturma planı sıra gösterim testi
    val myStudent = com.example.data.model.Student(myChildId, "c1", "Elif Yazıcı", "14", "Kız")
    val otherStudent = com.example.data.model.Student(otherStudentId, "c1", "Can Demir", "25", "Erkek")

    val childDeskInfo = privacyHelper.getDeskDisplayInfo(myChildId, myStudent, linkedIds)
    assertTrue(childDeskInfo.second) // isChild = true
    assertEquals("Elif Yazıcı", childDeskInfo.first)

    val otherDeskInfo = privacyHelper.getDeskDisplayInfo(otherStudentId, otherStudent, linkedIds)
    assertFalse(otherDeskInfo.second) // isChild = false
    assertEquals("Öğrenci", otherDeskInfo.first)
  }

  @Test
  fun testParentLinkEvaluationAndSync() {
    val unlinkedStudent = com.example.data.model.Student(
      id = "std_test_1",
      studentNumber = "45",
      fullName = "SEMİH AHMET KAVAKOĞLU",
      gender = "Erkek",
      parentInviteCode = "TD8GDLU8",
      parentName = null,
      parentEmail = null,
      linkedParents = emptyList()
    )
    assertFalse(unlinkedStudent.isParentLinked)
    assertEquals(0, unlinkedStudent.allLinkedParents.size)

    val linkedStudent = unlinkedStudent.copy(
      parentName = "Ahmet Kavakoğlu",
      parentEmail = "ahmet.kav@gmail.com",
      parentLinkedAt = "09 Kasım 2026, 14:00",
      parentLastLoginAt = "Bugün, 09:15"
    )
    assertTrue(linkedStudent.isParentLinked)
    assertEquals(1, linkedStudent.allLinkedParents.size)
    assertEquals("ahmet.kav@gmail.com", linkedStudent.allLinkedParents.first().email)
    assertEquals("Ahmet Kavakoğlu", linkedStudent.allLinkedParents.first().name)

    // Test ClassRegistryRepository sync
    val repo = com.example.data.repository.ClassRegistryRepository()
    repo.seedDefaultTestClassroom("test_uid")

    // Find student 45 by code
    val result = repo.findInSampleStudents(
      sanitizedCode = "94K7P2MN",
      currentUserEmail = "veli.test@gmail.com",
      currentUserFullName = "Veli Test"
    )
    assertNotNull(result)
    val (matchedStudent, _) = result!!
    assertTrue(matchedStudent.isParentLinked)
    assertEquals("veli.test@gmail.com", matchedStudent.parentEmail)

    // Verify repository's state flow is updated
    val updatedInRepo = repo.students.value.firstOrNull { it.id == matchedStudent.id }
    assertNotNull(updatedInRepo)
    assertTrue(updatedInRepo!!.isParentLinked)
    assertEquals("veli.test@gmail.com", updatedInRepo.parentEmail)

    // Test syncLinkedStudentsWithParent
    repo.syncLinkedStudentsWithParent(
      linkedStudentIds = listOf("std_326"),
      parentEmail = "gunes.veli@test.com",
      parentName = "Güneş Velisi"
    )
    val gunesInRepo = repo.students.value.firstOrNull { it.id == "std_326" }
    assertNotNull(gunesInRepo)
    assertTrue(gunesInRepo!!.isParentLinked)
    assertEquals("gunes.veli@test.com", gunesInRepo.parentEmail)
    assertEquals("Güneş Velisi", gunesInRepo.parentName)
  }

  @Test
  fun testAutoRoutingParentDetection() = kotlinx.coroutines.runBlocking {
    val repo = com.example.data.repository.ClassRegistryRepository()
    repo.seedDefaultTestClassroom("test_teacher_uid")

    // Link a student with a parent email
    repo.syncLinkedStudentsWithParent(
      linkedStudentIds = listOf("std_45"),
      parentEmail = "cihan.veli@gmail.com",
      parentName = "Cihan Veli"
    )

    // Query parent linked students by email
    val linkedStudents = repo.findStudentsLinkedToParent("cihan.veli@gmail.com")
    assertEquals(1, linkedStudents.size)
    val (foundStudent, foundClass) = linkedStudents.first()
    assertEquals("std_45", foundStudent.id)
    assertEquals("45", foundStudent.studentNumber)
    assertTrue(foundStudent.allLinkedParents.any { it.email == "cihan.veli@gmail.com" })
    assertNotNull(foundClass)

    // Unlinked email should return empty
    val unlinked = repo.findStudentsLinkedToParent("nonexistent.parent@gmail.com")
    assertTrue(unlinked.isEmpty())
  }

  @Test
  fun testParentPresenceAndInstantDisconnect() = kotlinx.coroutines.runBlocking {
    val now = System.currentTimeMillis()
    val repo = com.example.data.repository.ClassRegistryRepository()
    val sampleClass = repo.seedDefaultTestClassroom("test_teacher_uid")

    // Link student 402 with a parent
    val linkResult = repo.findInSampleStudents(
      sanitizedCode = "TD8GDLU8",
      currentUserEmail = "cihanogretmeniletisim@gmail.com",
      currentUserFullName = "Cihan Öğretmen İLETİŞİM"
    )
    assertNotNull(linkResult)
    val linkedStudent = linkResult!!.first
    assertTrue(linkedStudent.isParentLinked)
    assertTrue(linkedStudent.isParentCurrentlyActive(System.currentTimeMillis()))

    // When parent goes offline, isParentCurrentlyActive must be false and resolvedParentLastLoginDisplay must show the real date/time
    repo.updateParentPresence(
      classroomId = sampleClass.id,
      studentIds = listOf(linkedStudent.id),
      parentEmail = "cihanogretmeniletisim@gmail.com",
      parentName = "Cihan Öğretmen İLETİŞİM",
      isOnline = false
    )
    val offlineStudent = repo.students.value.first { it.id == linkedStudent.id }
    assertFalse(offlineStudent.isParentCurrentlyActive(System.currentTimeMillis()))
    assertTrue(offlineStudent.resolvedParentLastLoginDisplay().isNotBlank())
    assertFalse(offlineStudent.resolvedParentLastLoginDisplay().startsWith("Bugün"))

    // When teacher disconnects parent ("Bağlantıyı Kaldır" -> Evet), isParentLinked must immediately become false and linkedParents must be empty
    repo.updateStudentParentInfo(
      classroomId = sampleClass.id,
      studentId = linkedStudent.id,
      parentName = null,
      parentEmail = null,
      parentLinkedAt = null,
      parentLastLoginAt = null
    )
    val disconnectedStudent = repo.students.value.first { it.id == linkedStudent.id }
    assertFalse(disconnectedStudent.isParentLinked)
    assertTrue(disconnectedStudent.allLinkedParents.isEmpty())
    assertTrue(disconnectedStudent.linkedParents.isEmpty())

    // Default Teacher dashboard sub-page must be ANA_SAYFA
    val initialUiState = com.example.ui.viewmodel.BirizUiState()
    assertEquals(com.example.ui.viewmodel.DashboardSubPage.ANA_SAYFA, initialUiState.currentSubPage)
  }

  @Test
  fun testSampleChatMessageFilteringDoesNotDropRealMessages() {
    val sampleMsg1 = com.example.data.model.ChatMessage(
      id = "msg_1",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      parentName = "Ali Velisi",
      parentEmail = "p@test.com",
      isFromTeacher = true,
      senderName = "Öğretmen",
      text = "Örnek mesaj",
      timestamp = 1700000000000L
    )
    val realTimestampMsg = sampleMsg1.copy(id = "msg_1794500000000", text = "Gerçek mesaj")
    val uuidChatMsg = sampleMsg1.copy(id = "chat_3f9b2c1a-4d5e-4f6a-9b1c-1234567890ab", text = "UUID mesaj")

    assertTrue(com.example.util.CommunicationPersistenceHelper.isSampleChatMessage(sampleMsg1))
    assertFalse(com.example.util.CommunicationPersistenceHelper.isSampleChatMessage(realTimestampMsg))
    assertFalse(com.example.util.CommunicationPersistenceHelper.isSampleChatMessage(uuidChatMsg))
  }

  @Test
  fun testStaleUpdateNotificationAutoPruningByVersionAndCheckState() {
    val oldNotif = com.example.data.model.BirizNotification(
      id = "app_update_1084",
      type = com.example.data.model.NotificationType.APP_UPDATE,
      title = "Yeni Güncelleme Hazır (v1.0.84)",
      message = "Güncelleme açıklaması",
      timestamp = 100L,
      isRead = false,
      targetId = "1084",
      targetSubPageName = "APP_UPDATE"
    )
    val sameVersionNotif = oldNotif.copy(
      id = "app_update_1085",
      title = "Yeni Güncelleme Hazır (v1.0.85)",
      targetId = "1085"
    )
    val newerVersionNotif = oldNotif.copy(
      id = "app_update_1086",
      title = "Yeni Güncelleme Hazır (v1.0.86)",
      targetId = "1086"
    )
    val normalMessageNotif = com.example.data.model.BirizNotification(
      id = "msg_notif_std_1",
      type = com.example.data.model.NotificationType.MESSAGE,
      title = "Yeni Veli Mesajı",
      message = "Merhaba hocam",
      timestamp = 200L,
      isRead = false,
      targetId = "std_1",
      targetSubPageName = "ILETISIM_MESAJLAR"
    )

    val allNotifs = listOf(oldNotif, sameVersionNotif, newerVersionNotif, normalMessageNotif)

    // Installed v1.0.85 (code 1085) with available remote v1.0.86 -> keeps only 1086 + normal message
    val remoteNewerAvailable = com.example.util.UpdateInfo(
      isUpdateAvailable = true,
      currentVersionName = "1.0.85",
      currentVersionCode = 1085,
      latestVersionName = "1.0.86",
      latestVersionCode = 1086,
      downloadUrl = "https://example.com/app.apk",
      releaseNotes = "Yeni sürüm"
    )
    val prunedWhileNewerAvailable = com.example.util.NotificationLifecycleHelper.pruneStaleUpdateNotifications(
      notifications = allNotifs,
      currentVersionCode = 1085,
      currentVersionName = "1.0.85",
      latestCheckInfo = remoteNewerAvailable
    )
    assertEquals(2, prunedWhileNewerAvailable.size)
    assertTrue(prunedWhileNewerAvailable.any { it.id == "app_update_1086" })
    assertTrue(prunedWhileNewerAvailable.any { it.id == "msg_notif_std_1" })

    // When update check confirms app is already up-to-date -> removes ALL APP_UPDATE notifications
    val alreadyUpToDate = com.example.util.UpdateInfo(
      isUpdateAvailable = false,
      currentVersionName = "1.0.85",
      currentVersionCode = 1085,
      latestVersionName = "1.0.85",
      latestVersionCode = 1085,
      downloadUrl = "",
      releaseNotes = ""
    )
    val prunedWhenUpToDate = com.example.util.NotificationLifecycleHelper.pruneStaleUpdateNotifications(
      notifications = allNotifs,
      currentVersionCode = 1085,
      currentVersionName = "1.0.85",
      latestCheckInfo = alreadyUpToDate
    )
    assertEquals(1, prunedWhenUpToDate.size)
    assertEquals("msg_notif_std_1", prunedWhenUpToDate.first().id)
  }

  @Test
  fun testChatScreenActiveSuppressionAndNotificationRemoval() {
    // Teacher actively viewing std_1 chat in foreground -> suppress notification
    assertTrue(
      com.example.util.NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
        studentId = "std_1",
        viewerIsTeacher = true,
        viewerIsParent = false,
        isAppInForeground = true,
        isTeacherChatPageOpen = true,
        activeTeacherChatStudentId = "std_1",
        isParentCommTabActive = false,
        isParentChatSubTabActive = false,
        activeParentStudentId = null,
        isNotificationCenterOpen = false
      )
    )

    // Teacher viewing std_2 while message arrives for std_1 -> do NOT suppress
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
        studentId = "std_1",
        viewerIsTeacher = true,
        viewerIsParent = false,
        isAppInForeground = true,
        isTeacherChatPageOpen = true,
        activeTeacherChatStudentId = "std_2",
        isParentCommTabActive = false,
        isParentChatSubTabActive = false,
        activeParentStudentId = null,
        isNotificationCenterOpen = false
      )
    )

    // Parent actively viewing Chat sub-tab for std_1 in foreground -> suppress notification
    assertTrue(
      com.example.util.NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
        studentId = "std_1",
        viewerIsTeacher = false,
        viewerIsParent = true,
        isAppInForeground = true,
        isTeacherChatPageOpen = false,
        activeTeacherChatStudentId = null,
        isParentCommTabActive = true,
        isParentChatSubTabActive = true,
        activeParentStudentId = "std_1",
        isNotificationCenterOpen = false
      )
    )

    // Parent on Announcements sub-tab -> do NOT suppress chat notification
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
        studentId = "std_1",
        viewerIsTeacher = false,
        viewerIsParent = true,
        isAppInForeground = true,
        isTeacherChatPageOpen = false,
        activeTeacherChatStudentId = null,
        isParentCommTabActive = true,
        isParentChatSubTabActive = false,
        activeParentStudentId = "std_1",
        isNotificationCenterOpen = false
      )
    )

    // Notification center open or app in background -> do NOT suppress
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
        studentId = "std_1",
        viewerIsTeacher = false,
        viewerIsParent = true,
        isAppInForeground = false,
        isTeacherChatPageOpen = false,
        activeTeacherChatStudentId = null,
        isParentCommTabActive = true,
        isParentChatSubTabActive = true,
        activeParentStudentId = "std_1",
        isNotificationCenterOpen = false
      )
    )

    val notifs = listOf(
      com.example.data.model.BirizNotification(
        id = "msg_notif_std_1",
        type = com.example.data.model.NotificationType.MESSAGE,
        title = "Mesaj",
        message = "Merhaba",
        timestamp = 1L,
        targetSubPageName = "ILETISIM_MESAJLAR",
        targetId = "std_1"
      ),
      com.example.data.model.BirizNotification(
        id = "msg_notif_std_2",
        type = com.example.data.model.NotificationType.MESSAGE,
        title = "Mesaj 2",
        message = "Selam",
        timestamp = 2L,
        targetSubPageName = "ILETISIM_MESAJLAR",
        targetId = "std_2"
      )
    )
    val remaining = com.example.util.NotificationLifecycleHelper.removeMessageNotificationsForStudent(notifs, "std_1")
    assertEquals(1, remaining.size)
    assertEquals("msg_notif_std_2", remaining.first().id)
  }

  @Test
  fun testIncomingMessageViewerMatching() {
    val teacherMsg = com.example.data.model.ChatMessage(
      id = "chat_1",
      classId = "c1",
      studentId = "std_1",
      studentName = "Ali",
      studentNumber = "1",
      parentName = "Ali Velisi",
      parentEmail = "veli@example.com",
      isFromTeacher = true,
      senderName = "Cihan Öğretmen",
      text = "Merhaba",
      timestamp = 100L
    )
    val parentMsg = teacherMsg.copy(id = "chat_2", isFromTeacher = false, senderName = "Ali Velisi")

    // Teacher sees parent messages as incoming, never teacher messages
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = teacherMsg,
        viewerIsTeacher = true,
        viewerIsParent = false,
        linkedParentStudentIds = emptyList(),
        currentUserEmail = "ogretmen@example.com"
      )
    )
    assertTrue(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = parentMsg,
        viewerIsTeacher = true,
        viewerIsParent = false,
        linkedParentStudentIds = emptyList(),
        currentUserEmail = "ogretmen@example.com"
      )
    )

    // Linked parent sees matching student teacher messages, not own parent messages or other students
    assertTrue(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = teacherMsg,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("std_1"),
        currentUserEmail = "veli@example.com"
      )
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = parentMsg,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("std_1"),
        currentUserEmail = "veli@example.com"
      )
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = teacherMsg.copy(studentId = "std_other"),
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("std_1"),
        currentUserEmail = "veli@example.com"
      )
    )
  }

  @Test
  fun testPerUserMessageDeletionIsolation() {
    val msg = com.example.data.model.ChatMessage(
      id = "msg_100",
      classId = "c1",
      studentId = "std_1",
      studentName = "Ali",
      studentNumber = "1",
      parentName = "Ali Velisi",
      parentEmail = "veli1@example.com",
      isFromTeacher = true,
      senderName = "Öğretmen",
      text = "Ödev kontrolü",
      timestamp = 1_000L
    )

    // Öğretmen "Benden Sil" yaptığında sadece öğretmenden gizlenir; velide görünmeye devam eder
    val hiddenFromTeacher = msg.copy(hiddenForTeacher = true)
    assertFalse(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = hiddenFromTeacher,
        viewerIsTeacher = true,
        viewerIsParent = false,
        currentParentEmail = "ogretmen@example.com",
        clearTimestamps = emptyMap()
      )
    )
    assertTrue(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = hiddenFromTeacher,
        viewerIsTeacher = false,
        viewerIsParent = true,
        currentParentEmail = "veli1@example.com",
        clearTimestamps = emptyMap()
      )
    )

    // Veli "Benden Sil" yaptığında sadece o veliden gizlenir; öğretmende ve 2. velide görünmeye devam eder
    val hiddenFromParent1 = msg.copy(hiddenForParentEmails = listOf("veli1@example.com"))
    assertFalse(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = hiddenFromParent1,
        viewerIsTeacher = false,
        viewerIsParent = true,
        currentParentEmail = "veli1@example.com",
        clearTimestamps = emptyMap()
      )
    )
    assertTrue(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = hiddenFromParent1,
        viewerIsTeacher = true,
        viewerIsParent = false,
        currentParentEmail = "ogretmen@example.com",
        clearTimestamps = emptyMap()
      )
    )
    assertTrue(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = hiddenFromParent1,
        viewerIsTeacher = false,
        viewerIsParent = true,
        currentParentEmail = "veli2@example.com",
        clearTimestamps = emptyMap()
      )
    )
  }

  @Test
  fun testClearChatHistoryWatermarkIsolation() {
    val oldMsg = com.example.data.model.ChatMessage(
      id = "msg_old",
      classId = "c1",
      studentId = "std_1",
      studentName = "Ali",
      studentNumber = "1",
      parentName = "Veli",
      parentEmail = "veli1@example.com",
      isFromTeacher = false,
      senderName = "Veli",
      text = "Eski mesaj",
      timestamp = 1_000L
    )
    val newMsg = oldMsg.copy(id = "msg_new", text = "Yeni mesaj", timestamp = 2_000L)

    // Öğretmen 1500ms'de std_1|veli1@example.com sohbetini temizlerse
    val clearKeys = com.example.util.ChatVisibilityHelper.teacherConversationClearKeys(
      studentId = "std_1",
      parentEmail = "veli1@example.com",
      isSingleParentStudent = false
    )
    assertEquals(listOf("std_1|veli1@example.com"), clearKeys)
    val teacherClearMap = mapOf("std_1|veli1@example.com" to 1_500L)

    val visibleForTeacher = com.example.util.ChatVisibilityHelper.filterVisibleMessages(
      messages = listOf(oldMsg, newMsg),
      viewerIsTeacher = true,
      viewerIsParent = false,
      currentParentEmail = "ogretmen@example.com",
      clearTimestamps = teacherClearMap
    )
    assertEquals(listOf("msg_new"), visibleForTeacher.map { it.id })

    // Veli geçmişi temizlemediği için eski + yeni tüm mesajları görmeye devam eder
    val visibleForParent = com.example.util.ChatVisibilityHelper.filterVisibleMessages(
      messages = listOf(oldMsg, newMsg),
      viewerIsTeacher = false,
      viewerIsParent = true,
      currentParentEmail = "veli1@example.com",
      clearTimestamps = emptyMap()
    )
    assertEquals(listOf("msg_old", "msg_new"), visibleForParent.map { it.id })
  }

  @Test
  fun testChatDateDividerLabels() {
    val cal = java.util.Calendar.getInstance()
    cal.set(2026, java.util.Calendar.MAY, 15, 14, 30, 0)
    val now = cal.timeInMillis
    val sameDayEarlier = now - 3_600_000L
    val yesterday = now - 86_400_000L

    assertEquals("Bugün", com.example.util.ChatVisibilityHelper.formatChatDateDivider(sameDayEarlier, now))
    assertEquals("Dün", com.example.util.ChatVisibilityHelper.formatChatDateDivider(yesterday, now))
  }

  @Test
  fun testActivityNotificationsAllNineEventsAndDeduplication() {
    val helper = com.example.util.ActivityNotificationHelper
    val baseline = 10_000L
    val now = 20_000L
    val students = listOf(
      com.example.data.model.Student(id = "std_1", studentNumber = "12", fullName = "Ali Yılmaz", gender = "Erkek"),
      com.example.data.model.Student(id = "std_2", studentNumber = "18", fullName = "Zeynep Demir", gender = "Kız"),
      com.example.data.model.Student(id = "std_3", studentNumber = "21", fullName = "Mehmet Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "std_4", studentNumber = "25", fullName = "Elif Can", gender = "Kız")
    )

    // Pre-baseline old items must be silently recorded without generating bell notifications
    val oldSnapshot = com.example.util.ActivityNotificationHelper.ActivitySnapshot(
      announcements = listOf(
        com.example.data.model.Announcement(
          id = "ann_old",
          classId = "c1",
          title = "Eski Duyuru",
          content = "Geçen haftadan",
          targetType = com.example.data.model.AnnouncementTargetType.ALL_CLASS,
          createdAt = 1_000L,
          updatedAt = 1_000L
        )
      ),
      books = listOf(
        com.example.data.model.Book(
          id = "book_old",
          registrationNo = 1,
          name = "Eski Kitap",
          createdAt = 2_000L,
          updatedAt = 2_000L
        )
      ),
      students = students
    )
    val initialRes = helper.evaluateParentNotifications(
      previous = null,
      current = oldSnapshot,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now
    )
    assertTrue("Old items before baseline must not notify", initialRes.newNotifications.isEmpty())
    assertTrue(initialRes.updatedSeenKeys.contains("ann_ann_old_1000"))

    // Now trigger active events after baseline (adding a book alone must NOT notify)
    val fullSnapshot = com.example.util.ActivityNotificationHelper.ActivitySnapshot(
      announcements = oldSnapshot.announcements + listOf(
        com.example.data.model.Announcement(
          id = "ann_new",
          classId = "c1",
          title = "Gezi İzni",
          content = "Yarın müze gezimiz var.",
          targetType = com.example.data.model.AnnouncementTargetType.ALL_CLASS,
          createdAt = 12_000L,
          updatedAt = 12_000L
        ),
        com.example.data.model.Announcement(
          id = "ann_other",
          classId = "c1",
          title = "Diğer Öğrenci Duyurusu",
          content = "Sadece std_2 için",
          targetType = com.example.data.model.AnnouncementTargetType.SPECIFIC_STUDENTS,
          targetStudentIds = listOf("std_2"),
          createdAt = 12_500L,
          updatedAt = 12_500L
        )
      ),
      starRecords = listOf(
        com.example.data.model.StarRewardRecord(
          id = "star_1",
          classId = "c1",
          studentId = "std_1",
          studentName = "Ali Yılmaz",
          studentNumber = "12",
          categoryId = "cat_math",
          categoryName = "Matematik",
          starCount = 3,
          note = "Harika çözüm",
          timestamp = 13_000L
        ),
        com.example.data.model.StarRewardRecord(
          id = "star_other",
          classId = "c1",
          studentId = "std_2",
          studentName = "Zeynep Demir",
          studentNumber = "18",
          categoryId = "cat_tr",
          categoryName = "Türkçe",
          starCount = 5,
          note = "",
          timestamp = 13_100L
        )
      ),
      books = listOf(
        oldSnapshot.books.first().copy(
          activeAssignments = listOf(
            com.example.data.model.ActiveAssignment("std_1", "Ali Yılmaz", 14_000L)
          ),
          status = "Okunuyor",
          updatedAt = 14_000L
        ),
        com.example.data.model.Book(
          id = "book_new",
          registrationNo = 2,
          name = "Küçük Prens",
          author = "Antoine de Saint-Exupéry",
          pageCount = 96,
          createdAt = 13_500L,
          updatedAt = 13_500L
        )
      ),
      readingRecords = listOf(
        com.example.data.model.ReadingRecord(
          id = "read_1",
          bookId = "book_new",
          bookName = "Küçük Prens",
          pageCount = 96,
          studentId = "std_1",
          studentName = "Ali Yılmaz",
          startDate = 13_600L,
          endDate = 14_500L,
          earnedStars = 10,
          createdAt = 14_500L
        )
      ),
      tournaments = listOf(
        com.example.data.model.Tournament(
          id = "tour_1",
          classRoomId = "c1",
          name = "Bahar Satranç Turnuvası",
          type = com.example.data.model.TournamentType.ELEME,
          participants = listOf("std_1", "std_2", "std_3", "std_4"),
          status = com.example.data.model.TournamentStatus.TAMAMLANDI,
          winnerId = "std_1",
          runnerUpId = "std_3",
          thirdPlaceId = "std_2",
          createdAt = 15_000L,
          updatedAt = 18_000L
        )
      ),
      matchesByTournament = mapOf(
        "tour_1" to listOf(
          com.example.data.model.TournamentMatch(
            id = "m_sf1",
            tournamentId = "tour_1",
            round = 1,
            stage = "knockout",
            matchCode = "R1-M1",
            player1Id = "std_1",
            player1Name = "Ali Yılmaz",
            player2Id = "std_2",
            player2Name = "Zeynep Demir",
            score1 = 2,
            score2 = 0,
            winnerId = "std_1",
            status = "completed",
            createdAt = 16_000L
          ),
          com.example.data.model.TournamentMatch(
            id = "m_final",
            tournamentId = "tour_1",
            round = 2,
            stage = "knockout",
            matchCode = "R2-M1",
            player1Id = "std_1",
            player1Name = "Ali Yılmaz",
            player2Id = "std_3",
            player2Name = "Mehmet Kaya",
            score1 = 2,
            score2 = 1,
            winnerId = "std_1",
            status = "completed",
            createdAt = 17_000L
          )
        )
      ),
      students = students
    )

    val evalRes = helper.evaluateParentNotifications(
      previous = oldSnapshot,
      current = fullSnapshot,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = initialRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now
    )

    val titles = evalRes.newNotifications.map { it.title }
    // Other students' targeted items must not leak
    assertFalse(evalRes.newNotifications.any { it.message.contains("Zeynep Demir +5") || it.id.contains("ann_other") || it.id.contains("star_other") })
    // 1. Duyuru yayınlandı
    assertTrue(titles.any { it.contains("Yeni Sınıf Duyurusu") })
    // 2. Yıldız eklendi
    assertTrue(titles.any { it.contains("Yıldız Kazandı") })
    // 3. Kitaplığa yeni kitap eklendiğinde bildirim OLUŞMAMALI
    assertFalse("Adding a new book must not generate a notification", titles.any { it.contains("Yeni Kitap") })
    // 4. Kitap ödünç alındı
    assertTrue(titles.any { it.contains("Ödünç Alındı") })
    // 5. Kitap iade edildi
    assertTrue(titles.any { it.contains("İade Edildi") })
    // 6. Turnuvaya katıldı
    assertTrue(titles.any { it.contains("Turnuvaya Katıldı") })
    // 7. Turnuvada maç yaptı (2 maç tamamladı -> 2 maç bildirimi)
    assertEquals(2, titles.count { it.contains("Turnuva Maçı Tamamlandı") })
    // 8. Turnuvada tur atladı (Round 2 Final)
    assertTrue(evalRes.newNotifications.any { it.title.contains("Tur Atladı") && it.message.contains("Final") })
    // 9. Turnuvayı ne olarak / kaçıncı bitirdi
    assertTrue(evalRes.newNotifications.any { it.title.contains("Turnuva Sonuçlandı") && it.message.contains("1. sırada") && it.message.contains("Şampiyon") })

    // Re-evaluating the same snapshot must NOT generate duplicate notifications
    val repeatRes = helper.evaluateParentNotifications(
      previous = fullSnapshot,
      current = fullSnapshot,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = evalRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 1_000L
    )
    assertTrue("No duplicate notifications on repeated snapshot", repeatRes.newNotifications.isEmpty())
  }

  @Test
  fun testTournamentPlacementDescriptionsAcrossFormats() {
    val helper = com.example.util.ActivityNotificationHelper
    val students = (1..8).map {
      com.example.data.model.Student(
        id = "s$it",
        studentNumber = "$it",
        fullName = "Öğrenci $it",
        gender = if (it % 2 == 0) "Kız" else "Erkek"
      )
    }

    // 1. Knockout podium & 4th place & Quarter Finalist
    val koTournament = com.example.data.model.Tournament(
      id = "t_ko_place",
      classRoomId = "c1",
      name = "Mangala Kupası",
      type = com.example.data.model.TournamentType.ELEME,
      participants = (1..8).map { "s$it" },
      status = com.example.data.model.TournamentStatus.TAMAMLANDI,
      winnerId = "s1",
      runnerUpId = "s2",
      thirdPlaceId = "s3"
    )
    val koMatches = listOf(
      com.example.data.model.TournamentMatch(id = "qf1", tournamentId = "t_ko_place", round = 1, stage = "knockout", matchCode = "R1-M1", player1Id = "s1", player2Id = "s5", winnerId = "s1", status = "completed"),
      com.example.data.model.TournamentMatch(id = "qf2", tournamentId = "t_ko_place", round = 1, stage = "knockout", matchCode = "R1-M2", player1Id = "s2", player2Id = "s6", winnerId = "s2", status = "completed"),
      com.example.data.model.TournamentMatch(id = "qf3", tournamentId = "t_ko_place", round = 1, stage = "knockout", matchCode = "R1-M3", player1Id = "s3", player2Id = "s7", winnerId = "s3", status = "completed"),
      com.example.data.model.TournamentMatch(id = "qf4", tournamentId = "t_ko_place", round = 1, stage = "knockout", matchCode = "R1-M4", player1Id = "s4", player2Id = "s8", winnerId = "s4", status = "completed"),
      com.example.data.model.TournamentMatch(id = "sf1", tournamentId = "t_ko_place", round = 2, stage = "knockout", matchCode = "R2-M1", player1Id = "s1", player2Id = "s3", winnerId = "s1", status = "completed"),
      com.example.data.model.TournamentMatch(id = "sf2", tournamentId = "t_ko_place", round = 2, stage = "knockout", matchCode = "R2-M2", player1Id = "s2", player2Id = "s4", winnerId = "s2", status = "completed"),
      com.example.data.model.TournamentMatch(id = "3rd", tournamentId = "t_ko_place", round = 3, stage = "knockout", matchCode = "R3-3RD", player1Id = "s3", player2Id = "s4", winnerId = "s3", isThirdPlaceMatch = true, status = "completed"),
      com.example.data.model.TournamentMatch(id = "fin", tournamentId = "t_ko_place", round = 3, stage = "knockout", matchCode = "R3-FIN", player1Id = "s1", player2Id = "s2", winnerId = "s1", status = "completed")
    )

    assertTrue(helper.computeStudentTournamentPlacement(koTournament, koMatches, "s1", students).contains("Şampiyon"))
    assertTrue(helper.computeStudentTournamentPlacement(koTournament, koMatches, "s2", students).contains("2. sırada"))
    assertTrue(helper.computeStudentTournamentPlacement(koTournament, koMatches, "s3", students).contains("3. sırada"))
    assertEquals("4. sırada (Yarı Finalist)", helper.computeStudentTournamentPlacement(koTournament, koMatches, "s4", students))
    val qfDesc = helper.computeStudentTournamentPlacement(koTournament, koMatches, "s5", students)
    assertTrue("Expected Çeyrek Finalist in $qfDesc", qfDesc.contains("Çeyrek Finalist"))

    // 2. League tournament ordinal rank + points
    val leagueTournament = com.example.data.model.Tournament(
      id = "t_lig_place",
      classRoomId = "c1",
      name = "Sınıf Ligi",
      type = com.example.data.model.TournamentType.LIG,
      participants = listOf("s1", "s2", "s3"),
      status = com.example.data.model.TournamentStatus.TAMAMLANDI,
      winnerId = "s2"
    )
    val leagueMatches = listOf(
      com.example.data.model.TournamentMatch(id = "lm1", tournamentId = "t_lig_place", round = 1, stage = "group", player1Id = "s2", player2Id = "s1", score1 = 3, score2 = 0, winnerId = "s2", status = "completed"),
      com.example.data.model.TournamentMatch(id = "lm2", tournamentId = "t_lig_place", round = 2, stage = "group", player1Id = "s1", player2Id = "s3", score1 = 2, score2 = 0, winnerId = "s1", status = "completed")
    )
    val s1LeagueRank = helper.computeStudentTournamentPlacement(leagueTournament, leagueMatches, "s1", students)
    assertTrue("Expected 2. sırada and 3 Puan in $s1LeagueRank", s1LeagueRank.contains("2. sırada") && s1LeagueRank.contains("3 Puan"))
  }

  @Test
  fun testAnnouncementIdentityFormattingAndLegacyResolution() {
    val helper = com.example.util.AnnouncementIdentityHelper
    val student = com.example.data.model.Student(
      id = "s45",
      studentNumber = "45",
      fullName = "SEMİH AHMET KAVAKOĞLU",
      gender = "Erkek",
      parentName = "Cihan Öğretmen İLETİŞİM",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(
          email = "cihan@example.com",
          name = "Cihan Öğretmen İLETİŞİM",
          relationship = "Veli"
        )
      )
    )

    val label = helper.formatStudentParentLabel(student, "Cihan Öğretmen İLETİŞİM")
    assertEquals("45 SEMİH AHMET KAVAKOĞLU Velisi (Cihan Öğretmen İLETİŞİM)", label)

    // Existing/legacy raw Google display name should resolve cleanly to student+parent label for teacher display
    val resolvedLegacy = helper.resolveDisplayLabelForTeacher("Cihan Öğretmen İLETİŞİM", listOf(student))
    assertEquals("45 SEMİH AHMET KAVAKOĞLU Velisi (Cihan Öğretmen İLETİŞİM)", resolvedLegacy)

    // Expected recipients list includes student+parent formatting
    val expected = helper.formatExpectedRecipientsForAnnouncement(
      targetType = com.example.data.model.AnnouncementTargetType.ALL_CLASS,
      targetStudentIds = emptyList(),
      allStudents = listOf(student)
    )
    assertEquals(listOf("45 SEMİH AHMET KAVAKOĞLU Velisi (Cihan Öğretmen İLETİŞİM)"), expected)
  }

  @Test
  fun testAnnouncementPollSingleVoteImmutabilityAndReadReceiptMatching() {
    val helper = com.example.util.AnnouncementIdentityHelper
    val student = com.example.data.model.Student(
      id = "s45",
      studentNumber = "45",
      fullName = "SEMİH AHMET KAVAKOĞLU",
      gender = "Erkek",
      parentName = "Cihan Öğretmen İLETİŞİM"
    )
    val voterLabel = helper.formatParentActionLabel(student, listOf(student), "Cihan Öğretmen İLETİŞİM")
    val aliases = helper.voterAliasesForParent(student, listOf(student), "Cihan Öğretmen İLETİŞİM")

    val poll = com.example.data.model.AnnouncementPoll(
      id = "poll_1",
      question = "Geziye katılacak mısınız?",
      options = listOf(
        com.example.data.model.PollOption(id = "opt_yes", text = "Evet"),
        com.example.data.model.PollOption(id = "opt_no", text = "Hayır")
      )
    )

    // First vote succeeds
    val afterFirstVote = helper.applySingleVote(poll, "opt_yes", voterLabel, aliases)
    assertNotNull(afterFirstVote)
    assertEquals(1, afterFirstVote!!.totalVotes)
    assertTrue(helper.hasVotedInPoll(afterFirstVote, aliases))

    // Changing vote to "opt_no" MUST be blocked (returns null)
    val attemptChange = helper.applySingleVote(afterFirstVote, "opt_no", voterLabel, aliases)
    assertNull("Changing answer after voting must not be allowed", attemptChange)

    // Even if voter already voted with legacy raw name, changing/re-voting must be blocked
    val legacyVotedPoll = poll.copy(
      options = listOf(
        com.example.data.model.PollOption(
          id = "opt_yes",
          text = "Evet",
          voterParentNames = listOf("Cihan Öğretmen İLETİŞİM")
        ),
        com.example.data.model.PollOption(id = "opt_no", text = "Hayır")
      )
    )
    assertTrue(helper.hasVotedInPoll(legacyVotedPoll, aliases))
    assertNull(helper.applySingleVote(legacyVotedPoll, "opt_no", voterLabel, aliases))

    // Read receipt matching works for both formatted and legacy parent names
    val ann = com.example.data.model.Announcement(
      id = "ann1",
      classId = "c1",
      title = "Test",
      content = "Test",
      readReceipts = mapOf("Cihan Öğretmen İLETİŞİM" to 123456L)
    )
    assertEquals(123456L, helper.findStudentReadTimestamp(student, ann.readReceipts))
    val summary = helper.resolveAnnouncementReadSummary(ann, listOf(student))
    assertEquals(1 to 1, summary)
  }

  @Test
  fun testFullClassroomStarRankingWithKvkkAnonymization() {
    val allStudents = (1..25).map { idx ->
      com.example.data.model.Student(
        id = "std_$idx",
        studentNumber = "$idx",
        fullName = "ÖĞRENCİ $idx",
        gender = if (idx % 2 == 0) "Kız" else "Erkek"
      )
    }
    val stars = listOf(
      com.example.data.model.StarRewardRecord(
        id = "sr1", classId = "c1", studentId = "std_5", studentName = "ÖĞRENCİ 5",
        studentNumber = "5", categoryId = "math", categoryName = "Matematik", starCount = 48,
        note = "Ders başarısı"
      ),
      com.example.data.model.StarRewardRecord(
        id = "sr2", classId = "c1", studentId = "std_12", studentName = "ÖĞRENCİ 12",
        studentNumber = "12", categoryId = "book", categoryName = "Kitap Kurdu", starCount = 24,
        note = "Kitap okuma"
      ),
      com.example.data.model.StarRewardRecord(
        id = "sr3", classId = "c1", studentId = "std_20", studentName = "ÖĞRENCİ 20",
        studentNumber = "20", categoryId = "tr", categoryName = "Türkçe", starCount = 30,
        note = "Ödev tamamlama"
      )
    )

    val ranked = com.example.util.ParentPrivacyHelper.buildMaskedClassStarRanking(
      allStudents = allStudents,
      allClassStars = stars,
      linkedStudentIds = setOf("std_5", "std_12"),
      activeStudentId = "std_5"
    )

    // All 25 students MUST appear (no 15-student cap!)
    assertEquals(25, ranked.size)
    // Order: std_5 (48), std_20 (30), std_12 (24), then all remaining 0-star students
    assertEquals(1, ranked[0].rank)
    assertEquals("ÖĞRENCİ 5 (Çocuğunuz)", ranked[0].displayName)
    assertEquals(48, ranked[0].starCount)
    assertTrue(ranked[0].isActiveChild)

    // Classmate std_20 MUST be KVKK anonymized to "Öğrenci" while still showing 30 stars!
    assertEquals(2, ranked[1].rank)
    assertEquals("Öğrenci", ranked[1].displayName)
    assertEquals(30, ranked[1].starCount)
    assertFalse(ranked[1].isMyChild)

    // Second linked child std_12 is 3rd
    assertEquals(3, ranked[2].rank)
    assertEquals("ÖĞRENCİ 12 (Çocuğunuz)", ranked[2].displayName)
    assertEquals(24, ranked[2].starCount)

    // 0-star classmates also included and anonymized
    assertTrue(ranked.drop(3).all { it.displayName == "Öğrenci" && it.starCount == 0 })
  }

  @Test
  fun testPollVoteLockedByAccountKeysAcrossNameChange() {
    val helper = com.example.util.AnnouncementIdentityHelper
    val accountKeys = helper.buildVoterAccountKeys(userId = "uid_parent_1", userEmail = "Parent1@Example.com")
    val poll = com.example.data.model.AnnouncementPoll(
      id = "poll_acc",
      question = "Müze gezisi saati?",
      options = listOf(
        com.example.data.model.PollOption(id = "opt_a", text = "Sabah"),
        com.example.data.model.PollOption(id = "opt_b", text = "Öğleden sonra")
      )
    )

    val afterVote = helper.applySingleVote(
      poll = poll,
      optionId = "opt_a",
      voterLabel = "12 ALİ Velisi (Eski İsim)",
      voterAliases = setOf("Eski İsim"),
      voterAccountKeys = accountKeys
    )
    assertNotNull(afterVote)
    assertEquals(1, afterVote!!.totalVotes)
    assertTrue(afterVote.options.first().voterIds.contains("uid:uid_parent_1"))
    assertTrue(afterVote.options.first().voterIds.contains("email:parent1@example.com"))

    // Even if parent changes display name or student aliases don't match, same uid/email MUST be blocked
    assertTrue(helper.hasVotedInPoll(afterVote, setOf("Tamamen Farklı İsim"), accountKeys))
    val attemptReVote = helper.applySingleVote(
      poll = afterVote,
      optionId = "opt_b",
      voterLabel = "99 VELİ Velisi (Tamamen Farklı İsim)",
      voterAliases = setOf("Tamamen Farklı İsim"),
      voterAccountKeys = accountKeys
    )
    assertNull("Changing or re-voting with same account keys must be rejected", attemptReVote)
  }

  @Test
  fun testPollVotePerStudentFairnessAcrossMultipleParentsAndTwins() {
    val helper = com.example.util.AnnouncementIdentityHelper
    val studentA = com.example.data.model.Student(
      id = "stu_a",
      studentNumber = "12",
      fullName = "ALİ YILMAZ",
      gender = "Erkek",
      parentName = "Ayşe Yılmaz",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(email = "anne@example.com", name = "Ayşe Yılmaz", relationship = "Anne"),
        com.example.data.model.LinkedParentAccount(email = "baba@example.com", name = "Mehmet Yılmaz", relationship = "Baba")
      )
    )
    val studentB = com.example.data.model.Student(
      id = "stu_b",
      studentNumber = "15",
      fullName = "ZEYNEP YILMAZ",
      gender = "Kız",
      parentName = "Ayşe Yılmaz",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(email = "anne@example.com", name = "Ayşe Yılmaz", relationship = "Anne")
      )
    )
    val linkedTwins = listOf(studentA, studentB)
    val poll = com.example.data.model.AnnouncementPoll(
      id = "poll_fair",
      question = "Müze gezisi günü?",
      options = listOf(
        com.example.data.model.PollOption(id = "opt_a", text = "Çarşamba"),
        com.example.data.model.PollOption(id = "opt_b", text = "Perşembe")
      )
    )

    // 1. Anne (Device A) studentA adına oy kullanır -> öğrenci bazlı anahtar (student:stu_a) yazılır
    val motherKeysA = helper.buildVoterAccountKeys(userId = "uid_anne", userEmail = "anne@example.com", studentId = studentA.id)
    assertEquals(setOf("student:stu_a"), motherKeysA)
    val motherLabelA = helper.formatStudentVoteLabel(studentA, "Ayşe Yılmaz")
    val motherAliasesA = helper.voterAliasesForParent(studentA, linkedTwins, "Ayşe Yılmaz")
    val afterMotherA = helper.applySingleVote(
      poll = poll,
      optionId = "opt_a",
      voterLabel = motherLabelA,
      voterAliases = motherAliasesA,
      voterAccountKeys = motherKeysA,
      activeStudent = studentA
    )
    assertNotNull(afterMotherA)
    assertEquals(1, afterMotherA!!.totalVotes)

    // 2. Baba (Device B, farklı hesap/isim) AYNI öğrenci (studentA) adına tekrar oy kullanamamalı
    val fatherKeysA = helper.buildVoterAccountKeys(userId = "uid_baba", userEmail = "baba@example.com", studentId = studentA.id)
    val fatherAliasesA = helper.voterAliasesForParent(studentA, listOf(studentA), "Mehmet Yılmaz")
    assertTrue(helper.hasVotedInPoll(afterMotherA, fatherAliasesA, fatherKeysA, activeStudent = studentA))
    val fatherAttemptA = helper.applySingleVote(
      poll = afterMotherA,
      optionId = "opt_b",
      voterLabel = helper.formatStudentVoteLabel(studentA, "Mehmet Yılmaz"),
      voterAliases = fatherAliasesA,
      voterAccountKeys = fatherKeysA,
      activeStudent = studentA
    )
    assertNull("Second parent device for same student MUST NOT cast a duplicate vote", fatherAttemptA)

    // 2b. Eski format (voterIds boş olsa bile öğrenci etiket prefix'i eşleşerek) Babayı engellemeli
    val legacyLabelOnlyPoll = poll.copy(
      options = listOf(
        com.example.data.model.PollOption(id = "opt_a", text = "Çarşamba", voterParentNames = listOf("12 ALİ YILMAZ Velisi (Ayşe Yılmaz)")),
        com.example.data.model.PollOption(id = "opt_b", text = "Perşembe")
      )
    )
    assertNull(
      helper.applySingleVote(
        poll = legacyLabelOnlyPoll,
        optionId = "opt_b",
        voterLabel = helper.formatStudentVoteLabel(studentA, "Mehmet Yılmaz"),
        voterAliases = emptySet(),
        voterAccountKeys = emptySet(),
        activeStudent = studentA
      )
    )

    // 3. Aynı veli (Anne) ikinci çocuğu (studentB) için BAĞIMSIZ 1 oy kullanabilmeli
    val motherKeysB = helper.buildVoterAccountKeys(userId = "uid_anne", userEmail = "anne@example.com", studentId = studentB.id)
    val motherAliasesB = helper.voterAliasesForParent(studentB, linkedTwins, "Ayşe Yılmaz")
    assertFalse("Sibling B must NOT be locked by sibling A's vote", helper.hasVotedInPoll(afterMotherA, motherAliasesB, motherKeysB, activeStudent = studentB))
    val afterMotherB = helper.applySingleVote(
      poll = afterMotherA,
      optionId = "opt_b",
      voterLabel = helper.formatStudentVoteLabel(studentB, "Ayşe Yılmaz"),
      voterAliases = motherAliasesB,
      voterAccountKeys = motherKeysB,
      activeStudent = studentB
    )
    assertNotNull("Parent with 2 linked children must get 1 vote per child", afterMotherB)
    assertEquals(2, afterMotherB!!.totalVotes)

    // 4. Ancak studentB için ikinci kez oy vermeye çalışırsa engellenmeli
    assertNull(
      helper.applySingleVote(
        poll = afterMotherB,
        optionId = "opt_a",
        voterLabel = helper.formatStudentVoteLabel(studentB, "Ayşe Yılmaz"),
        voterAliases = motherAliasesB,
        voterAccountKeys = motherKeysB,
        activeStudent = studentB
      )
    )
  }

  @Test
  fun testGiftAndDailyQuizPerStudentFairnessInvariants() {
    // Doğum günü hediyesi ve arkadaş doğum günü belgeleri veli hesabına değil öğrenci ID'sine deterministik bağlanır
    val claim1 = com.example.data.model.GiftEventEngine.birthdayClaimDocId("stu_1", "2026-12-25")
    val claim2 = com.example.data.model.GiftEventEngine.birthdayClaimDocId("stu_2", "2026-12-25")
    assertTrue(claim1 != claim2)
    assertTrue(claim1.contains("stu_1"))

    val peerDoc = com.example.data.model.GiftEventEngine.birthdayPeerClaimDocId("2026-12-25", "recipient_1", "sender_1")
    val siblingPeerDoc = com.example.data.model.GiftEventEngine.birthdayPeerClaimDocId("2026-12-25", "recipient_1", "sender_2")
    assertEquals("bdaypeer_2026-12-25_recipient_1_from_sender_1", peerDoc)
    assertTrue(peerDoc != siblingPeerDoc)

    // Hediye paylaşım bütçesi ilk cihaz tüm yıldızı gönderdikten sonra 2. cihazı engeller
    val errExhausted = com.example.data.model.GiftEventEngine.validateSendBatch(
      senderId = "sender_1",
      classmateIds = listOf("r1", "r2"),
      wonStars = 10,
      alreadySentMap = mapOf("r1" to 10),
      draftDeltaMap = mapOf("r2" to 1),
      sharingRule = com.example.data.model.GiftSharingRule.FREE_CHOICE_MAX_TEN,
      maxPerFriend = 10
    )
    assertNotNull("Exhausted per-student gift budget must reject second device batch", errExhausted)

    // Günün soruları bulut çakışma çözümünde başka veli hesabından gelen aynı öğrenci teslimini yakalar
    val existingCloudSub = com.example.data.model.DailyQuizSubmission(
      id = "q1_stu_1",
      quizId = "q1",
      classId = "cls_1",
      publishDateKey = "2026-12-25",
      studentId = "stu_1",
      studentName = "ALİ YILMAZ",
      studentNumber = "12",
      submittedByParentEmail = "anne@example.com",
      correctCount = 4,
      totalQuestions = 5,
      totalStarsEarned = 8
    )
    val conflict = com.example.util.DailyQuizPersistenceHelper.resolveSubmissionConflict(
      submissionId = "q1_stu_1",
      localSubmissions = emptyList(),
      cloudExisting = existingCloudSub
    )
    assertTrue(conflict.isDuplicate)
    assertEquals(existingCloudSub, conflict.authoritativeSubmission)
  }

  @Test
  fun testRolloverVersionNaming101FormatAndComparison() {
    val manager = com.example.util.AppUpdateManager
    assertEquals(1099, manager.extractVersionCode("1.0.99"))
    assertEquals(1100, manager.extractVersionCode("1.0.100"))
    assertEquals(1100, manager.extractVersionCode("1.01.00"))
    assertEquals(1101, manager.extractVersionCode("1.01.01"))
    assertEquals(1205, manager.extractVersionCode("1.02.05"))

    assertTrue(manager.isRemoteNewer("1.01.00", 1100, "1.0.99", 1099))
    assertTrue(manager.isRemoteNewer("1.01.01", 1101, "1.0.100", 1100))
    assertTrue(manager.isRemoteNewer("1.01.01", 1101, "1.01.00", 1100))
    assertFalse(manager.isRemoteNewer("1.01.00", 1100, "1.01.01", 1101))

    val notif101 = com.example.data.model.BirizNotification(
      id = "app_update_v101",
      type = com.example.data.model.NotificationType.APP_UPDATE,
      title = "Yeni Güncelleme Hazır (v1.01.00)",
      message = "BİRİZ v1.01.00 yayında",
      timestamp = 100L,
      isRead = false,
      targetId = null,
      targetSubPageName = "APP_UPDATE"
    )
    assertEquals(1100, com.example.util.NotificationLifecycleHelper.extractUpdateNotificationVersionCode(notif101))
    assertTrue(com.example.util.NotificationLifecycleHelper.compareVersionNames("1.01.00", "1.0.99") > 0)
    assertTrue(com.example.util.NotificationLifecycleHelper.compareVersionNames("1.01.01", "1.01.00") > 0)
  }

  @Test
  fun testTournamentPdfSlotFormattingAndUuidResolution() {
    val helper = com.example.util.TournamentOutcomeHelper
    val students = listOf(
      com.example.data.model.Student(id = "u1", studentNumber = "1", fullName = "Ahmet Yılmaz", gender = "Erkek"),
      com.example.data.model.Student(id = "u2", studentNumber = "2", fullName = "Ayşe Demir", gender = "Kız"),
      com.example.data.model.Student(id = "u3", studentNumber = "3", fullName = "Mehmet Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "u4", studentNumber = "4", fullName = "Zeynep Ak", gender = "Kız")
    )
    val t = com.example.data.model.Tournament(
      id = "t_ko_slots",
      classRoomId = "c1",
      name = "Satranç",
      type = com.example.data.model.TournamentType.ELEME,
      participants = listOf("u1", "u2", "u3", "u4")
    )

    // Verify UUID -> fullName resolution (prevents UUID showing in league/group podiums)
    val pairs = helper.resolveParticipantPairs(t.participants, emptyList(), students)
    assertEquals("Ahmet Yılmaz", pairs.first { it.first == "u1" }.second)
    assertEquals("Zeynep Ak", pairs.first { it.first == "u4" }.second)

    val koMatches = com.example.util.TournamentEngine.generateKnockoutFixture(
      tournamentId = t.id,
      participants = pairs,
      isDoubleMatch = true
    )

    val finalMatch = koMatches.first { !it.isThirdPlaceMatch && it.round == 2 && !it.matchCode.endsWith("-R") }
    val thirdMatch = koMatches.first { it.isThirdPlaceMatch && !it.matchCode.endsWith("-R") }

    // Unplayed round 2 should show "... Maçının Kazananı" and "... Maçının Kaybedeni"
    assertEquals("R1-M1 Maçının Kazananı", helper.formatMatchSlotLabel(finalMatch, true, koMatches, students))
    assertEquals("R1-M2 Maçının Kazananı", helper.formatMatchSlotLabel(finalMatch, false, koMatches, students))
    assertEquals("R1-M1 Maçının Kaybedeni", helper.formatMatchSlotLabel(thirdMatch, true, koMatches, students))
    assertEquals("R1-M2 Maçının Kaybedeni", helper.formatMatchSlotLabel(thirdMatch, false, koMatches, students))

    // Bracket node columns should combine leg 1 + -R leg and retain source connector codes
    val cols = helper.buildBracketColumns(t, koMatches, students)
    assertEquals(2, cols.size)
    assertEquals(2, cols[1]!!.size)
    val finalNode = cols[2]!!.first { !it.isThirdPlaceMatch }
    assertEquals("R1-M1", finalNode.p1SourceBaseCode)
    assertEquals("R1-M2", finalNode.p2SourceBaseCode)
    assertEquals(2, finalNode.legs.size)
  }

  @Test
  fun testTournamentProjectedPlayoffAndGroupReports() {
    val helper = com.example.util.TournamentOutcomeHelper
    val students = (1..8).map {
      com.example.data.model.Student(id = "s$it", studentNumber = "$it", fullName = "Öğrenci $it", gender = "Kız")
    }
    val tournament = com.example.data.model.Tournament(
      id = "t_ge",
      classRoomId = "c1",
      name = "Grup + Eleme Futbol",
      type = com.example.data.model.TournamentType.GRUP_ELEME,
      participants = students.map { it.id },
      groupCount = 2,
      advancingPerGroup = 2,
      winnerSelectionMethod = com.example.data.model.WinnerSelectionMethod.SCORE
    )
    val pairs = helper.resolveParticipantPairs(tournament.participants, emptyList(), students)
    val groupMatches = com.example.util.TournamentEngine.generateGroupFixtures(
      tournamentId = tournament.id,
      participants = pairs,
      groupCount = 2,
      groupNaming = "letters",
      isDoubleMatch = false
    ).mapIndexed { index, m ->
      if (index == 0) m.copy(status = "completed", score1 = 3, score2 = 1, winnerId = m.player1Id) else m
    }

    val reports = helper.buildGroupReports(tournament, groupMatches, students)
    assertEquals(2, reports.size)
    assertEquals(1, reports.sumOf { it.completedCount })
    assertTrue(reports[0].lastCompletedMatchText.contains("3-1"))

    // Even when Play-Off hasn't been generated yet, projected Play-Off tree produces full Day-1 bracket
    val projected = helper.buildProjectedPlayoffMatches(tournament, reports, emptyList())
    assertTrue(projected.isNotEmpty())
    val projectedCols = helper.buildBracketColumns(tournament, projected, students)
    assertEquals(2, projectedCols.size) // Semi-Final (KO-R1-M1, KO-R1-M2) + Final & 3rd Place (R2)
    val semi1 = projectedCols[1]!!.first()
    assertTrue(semi1.player1Label.contains("1.si"))
    assertTrue(semi1.player2Label.contains("2.si"))
    val finalNode = projectedCols[2]!!.first { !it.isThirdPlaceMatch }
    assertEquals("KO-R1-M1 Maçının Kazananı", finalNode.player1Label)
    assertEquals("KO-R1-M2 Maçının Kazananı", finalNode.player2Label)
  }

  @Test
  fun testParentChildTournamentOutcomesAllTypes() {
    val helper = com.example.util.TournamentOutcomeHelper
    val students = (1..4).map {
      com.example.data.model.Student(id = "c$it", studentNumber = "$it", fullName = "Çocuk $it", gender = "Erkek")
    }
    val stars = com.example.data.model.TournamentStarRewards(
      enabled = true,
      firstPlaceStars = 15,
      secondPlaceStars = 10,
      thirdPlaceStars = 5,
      participationStars = 2
    )

    // 1. Completed League Tournament
    val leagueTournament = com.example.data.model.Tournament(
      id = "t_lig",
      classRoomId = "cl1",
      name = "Sınıf Ligi",
      type = com.example.data.model.TournamentType.LIG,
      status = com.example.data.model.TournamentStatus.TAMAMLANDI,
      participants = listOf("c1", "c2", "c3"),
      winnerSelectionMethod = com.example.data.model.WinnerSelectionMethod.SCORE,
      starRewards = stars
    )
    val ligMatches = listOf(
      com.example.data.model.TournamentMatch(
        id = "lm1", tournamentId = "t_lig", round = 1, matchCode = "L1-M1",
        player1Id = "c1", player1Name = "Çocuk 1", player2Id = "c2", player2Name = "Çocuk 2",
        score1 = 2, score2 = 0, winnerId = "c1", status = "completed", stage = "league"
      ),
      com.example.data.model.TournamentMatch(
        id = "lm2", tournamentId = "t_lig", round = 2, matchCode = "L2-M1",
        player1Id = "c1", player1Name = "Çocuk 1", player2Id = "c3", player2Name = "Çocuk 3",
        score1 = 3, score2 = 1, winnerId = "c1", status = "completed", stage = "league"
      )
    )
    val c1LeagueOutcome = helper.evaluateChildTournamentOutcome(leagueTournament, ligMatches, students, "c1")
    assertTrue(c1LeagueOutcome.isParticipant)
    assertEquals(1, c1LeagueOutcome.overallRank)
    assertEquals(15, c1LeagueOutcome.earnedStars)
    assertTrue(c1LeagueOutcome.headline.contains("Şampiyonu"))

    val c4NonParticipant = helper.evaluateChildTournamentOutcome(leagueTournament, ligMatches, students, "c4")
    assertFalse(c4NonParticipant.isParticipant)

    // 2. Completed Elimination Tournament (Champion, Runner-Up, 3rd, 4th)
    val koTournament = com.example.data.model.Tournament(
      id = "t_eleme",
      classRoomId = "cl1",
      name = "Bilgi Eleme",
      type = com.example.data.model.TournamentType.ELEME,
      status = com.example.data.model.TournamentStatus.TAMAMLANDI,
      participants = listOf("c1", "c2", "c3", "c4"),
      winnerId = "c1",
      runnerUpId = "c2",
      thirdPlaceId = "c3",
      starRewards = stars
    )
    val koMatches = listOf(
      com.example.data.model.TournamentMatch(
        id = "km1", tournamentId = "t_eleme", round = 1, matchCode = "R1-M1",
        player1Id = "c1", player2Id = "c3", winnerId = "c1", status = "completed", stage = "knockout"
      ),
      com.example.data.model.TournamentMatch(
        id = "km2", tournamentId = "t_eleme", round = 1, matchCode = "R1-M2",
        player1Id = "c2", player2Id = "c4", winnerId = "c2", status = "completed", stage = "knockout"
      ),
      com.example.data.model.TournamentMatch(
        id = "km3", tournamentId = "t_eleme", round = 2, matchCode = "R2-M-3RD",
        player1Id = "c3", player2Id = "c4", winnerId = "c3", isThirdPlaceMatch = true, status = "completed", stage = "knockout"
      ),
      com.example.data.model.TournamentMatch(
        id = "km4", tournamentId = "t_eleme", round = 2, matchCode = "R2-M1",
        player1Id = "c1", player2Id = "c2", winnerId = "c1", status = "completed", stage = "knockout"
      )
    )
    assertEquals(15, helper.evaluateChildTournamentOutcome(koTournament, koMatches, students, "c1").earnedStars)
    assertEquals(10, helper.evaluateChildTournamentOutcome(koTournament, koMatches, students, "c2").earnedStars)
    assertEquals(5, helper.evaluateChildTournamentOutcome(koTournament, koMatches, students, "c3").earnedStars)
    val c4FourthOutcome = helper.evaluateChildTournamentOutcome(koTournament, koMatches, students, "c4")
    assertEquals(4, c4FourthOutcome.overallRank)
    assertEquals(2, c4FourthOutcome.earnedStars)
    assertTrue(c4FourthOutcome.headline.contains("4."))

    // 3. Group + Elimination: eliminated in group stage
    val geTournament = com.example.data.model.Tournament(
      id = "t_ge_end",
      classRoomId = "cl1",
      name = "Grup+Eleme",
      type = com.example.data.model.TournamentType.GRUP_ELEME,
      status = com.example.data.model.TournamentStatus.TAMAMLANDI,
      participants = listOf("c1", "c2", "c3", "c4"),
      advancingPerGroup = 1,
      starRewards = stars
    )
    val geMatches = listOf(
      com.example.data.model.TournamentMatch(
        id = "gm1", tournamentId = "t_ge_end", round = 1, matchCode = "G1-M1",
        player1Id = "c1", player2Id = "c2", score1 = 3, score2 = 0, winnerId = "c1",
        groupId = "A", groupName = "A Grubu", status = "completed", stage = "group"
      ),
      com.example.data.model.TournamentMatch(
        id = "gm2", tournamentId = "t_ge_end", round = 1, matchCode = "G2-M1",
        player1Id = "c3", player2Id = "c4", score1 = 2, score2 = 1, winnerId = "c3",
        groupId = "B", groupName = "B Grubu", status = "completed", stage = "group"
      ),
      com.example.data.model.TournamentMatch(
        id = "gko1", tournamentId = "t_ge_end", round = 1, matchCode = "KO-R1-M1",
        player1Id = "c1", player2Id = "c3", score1 = 2, score2 = 1, winnerId = "c1",
        status = "completed", stage = "knockout"
      )
    )
    val c2ElimOutcome = helper.evaluateChildTournamentOutcome(geTournament, geMatches, students, "c2")
    assertEquals("Grup Aşaması", c2ElimOutcome.stageReached)
    assertTrue(c2ElimOutcome.headline.contains("Grup Aşamasında Elendi"))
    assertEquals(2, c2ElimOutcome.earnedStars)

    val c1ChampionOutcome = helper.evaluateChildTournamentOutcome(geTournament, geMatches, students, "c1")
    assertEquals(1, c1ChampionOutcome.overallRank)
    assertEquals(15, c1ChampionOutcome.earnedStars)
    assertTrue(c1ChampionOutcome.headline.contains("A Grubu"))
  }

  @Test
  fun testBackgroundUpdateApkCachePreservationAndVersionParsing() {
    assertEquals(1105, com.example.util.AppUpdateManager.parseVersionCodeFromApkFileName("Biriz_v1105.apk"))
    assertEquals(1105, com.example.util.AppUpdateManager.parseVersionCodeFromApkFileName("Biriz_v1105.apk.tmp"))
    assertNull(com.example.util.AppUpdateManager.parseVersionCodeFromApkFileName("Biriz_latest.apk"))
    assertNull(com.example.util.AppUpdateManager.parseVersionCodeFromApkFileName("notes.txt"))

    val newerApk = java.io.File("/tmp/Biriz_v1105.apk")
    val olderApk = java.io.File("/tmp/Biriz_v1100.apk")
    val legacyApk = java.io.File("/tmp/Biriz_latest.apk")
    val activeTmp = java.io.File("/tmp/Biriz_v1105.apk.tmp")

    // Newer cached APK must be preserved across app restarts (current = 1100)
    assertTrue(
      com.example.util.AppUpdateManager.shouldPreserveApkFile(
        file = newerApk,
        currentVersionCode = 1100,
        keepFile = null,
        activeKeepPath = null,
        isDownloading = false
      )
    )
    // Already-installed or older cached APK must be cleaned
    assertFalse(
      com.example.util.AppUpdateManager.shouldPreserveApkFile(
        file = olderApk,
        currentVersionCode = 1100,
        keepFile = null,
        activeKeepPath = null,
        isDownloading = false
      )
    )
    assertFalse(
      com.example.util.AppUpdateManager.shouldPreserveApkFile(
        file = legacyApk,
        currentVersionCode = 1100,
        keepFile = null,
        activeKeepPath = null,
        isDownloading = false
      )
    )
    // Active temp file is preserved while downloading, and cleaned up when idle
    assertTrue(
      com.example.util.AppUpdateManager.shouldPreserveApkFile(
        file = activeTmp,
        currentVersionCode = 1100,
        keepFile = null,
        activeKeepPath = null,
        isDownloading = true
      )
    )
    assertFalse(
      com.example.util.AppUpdateManager.shouldPreserveApkFile(
        file = activeTmp,
        currentVersionCode = 1100,
        keepFile = null,
        activeKeepPath = null,
        isDownloading = false
      )
    )
  }

  @Test
  fun testBackgroundUpdateDownloadControllerAndChannels() {
    assertEquals("biriz_update_download_progress", com.example.util.AppUpdateNotificationHelper.CHANNEL_DOWNLOAD_ID)
    assertEquals(2027, com.example.util.AppUpdateNotificationHelper.DOWNLOAD_NOTIFICATION_ID)
    assertEquals("extra_install_ready_apk", com.example.util.AppUpdateNotificationHelper.EXTRA_INSTALL_READY_APK)

    assertEquals("0.0 MB", com.example.util.AppUpdateDownloadController.formatBytesMb(0L))
    val onePointFiveMb = (1.5 * 1024 * 1024).toLong()
    assertEquals("1,5 MB", com.example.util.AppUpdateDownloadController.formatBytesMb(onePointFiveMb))

    val info = com.example.util.UpdateInfo(
      isUpdateAvailable = true,
      currentVersionName = "1.01.00",
      currentVersionCode = 1100,
      latestVersionName = "1.01.05",
      latestVersionCode = 1105,
      downloadUrl = "https://github.com/CHNZL/biriz/releases/download/v1.01.05/Biriz.apk",
      releaseNotes = "Arka plan güncelleme desteği"
    )
    com.example.util.AppUpdateDownloadController.updateProgress(info, 0.5f, 5_000_000L, 10_000_000L)
    assertTrue(com.example.util.AppUpdateDownloadController.isActivelyDownloading())

    com.example.util.AppUpdateDownloadController.markFailed(info, "Ağ zaman aşımı")
    assertFalse(com.example.util.AppUpdateDownloadController.isActivelyDownloading())
    assertTrue(com.example.util.AppUpdateDownloadController.state.value is com.example.util.BackgroundUpdateState.Failed)

    com.example.util.AppUpdateDownloadController.markIdle()
    assertTrue(com.example.util.AppUpdateDownloadController.state.value is com.example.util.BackgroundUpdateState.Idle)
  }

  @Test
  fun testTournamentParticipantCountResolution() {
    val helper = com.example.util.TournamentOutcomeHelper
    val explicitTournament = com.example.data.model.Tournament(
      id = "t_count_1",
      classRoomId = "c1",
      name = "Akıl ve Zeka Oyunları",
      participants = listOf("s1", "s2", "s3", "BYE", "s2", "WINNER_OF_R1-M1", "extra:Misafir")
    )
    assertEquals(4, helper.resolveParticipantCount(explicitTournament, emptyList()))

    val fallbackTournament = com.example.data.model.Tournament(
      id = "t_count_2",
      classRoomId = "c1",
      name = "Satranç",
      participants = emptyList()
    )
    val fallbackMatches = listOf(
      com.example.data.model.TournamentMatch(
        id = "m1",
        tournamentId = "t_count_2",
        round = 1,
        matchCode = "R1-M1",
        player1Id = "s1",
        player2Id = "s2"
      ),
      com.example.data.model.TournamentMatch(
        id = "m2",
        tournamentId = "t_count_2",
        round = 1,
        matchCode = "R1-M2",
        player1Id = "s3",
        player2Id = "BYE"
      ),
      com.example.data.model.TournamentMatch(
        id = "m3",
        tournamentId = "t_count_2",
        round = 2,
        matchCode = "R2-M1",
        player1Id = "WINNER_OF_R1-M1",
        player2Id = "s3"
      )
    )
    assertEquals(3, helper.resolveParticipantCount(fallbackTournament, fallbackMatches))
  }

  @Test
  fun testContentRangeHeaderParsingForResume() {
    assertEquals(25481216L, com.example.util.AppUpdateManager.parseTotalBytesFromContentRange("bytes 1048576-25481215/25481216"))
    assertEquals(-1L, com.example.util.AppUpdateManager.parseTotalBytesFromContentRange("bytes 0-100/*"))
    assertEquals(-1L, com.example.util.AppUpdateManager.parseTotalBytesFromContentRange(null))
    assertEquals(-1L, com.example.util.AppUpdateManager.parseTotalBytesFromContentRange(""))
  }

  @Test
  fun testParentLibraryTabsSearchAndKvkkStatusFiltering() {
    val helper = com.example.util.ParentLibraryHelper
    val studentId = "student_semih"
    val otherStudentId = "student_other"

    val books = listOf(
      com.example.data.model.Book(
        id = "b1",
        registrationNo = 12,
        name = "İnci Çiftliği",
        author = "Ahmet Yılmaz",
        pageCount = 120,
        status = "Okunuyor",
        activeAssignments = listOf(com.example.data.model.ActiveAssignment(studentId, "Semih", 2000L))
      ),
      com.example.data.model.Book(
        id = "b2",
        registrationNo = 5,
        name = "Küçük Prens",
        author = "Antoine de Saint-Exupery",
        pageCount = 96,
        status = "Rafta"
      ),
      com.example.data.model.Book(
        id = "b3",
        registrationNo = 19,
        name = "Şeker Portakalı",
        author = "Jose Mauro",
        pageCount = 184,
        status = "Okunuyor",
        activeAssignments = listOf(com.example.data.model.ActiveAssignment(otherStudentId, "Diğer", 3000L))
      ),
      com.example.data.model.Book(
        id = "b4",
        registrationNo = 3,
        name = "Işık Bahçesi",
        author = "Zeynep Demir",
        pageCount = 64,
        status = "Rafta"
      )
    )

    val records = listOf(
      com.example.data.model.ReadingRecord(
        id = "r1",
        bookId = "b2",
        bookName = "Küçük Prens",
        pageCount = 96,
        studentId = studentId,
        studentName = "Semih",
        startDate = 1000L,
        endDate = 5000L,
        earnedStars = 3
      ),
      com.example.data.model.ReadingRecord(
        id = "r2",
        bookId = "b_old",
        bookName = "Şermin ve Çiçekler",
        pageCount = 210,
        studentId = studentId,
        studentName = "Semih",
        startDate = 2000L,
        endDate = 8000L,
        earnedStars = 5
      )
    )

    // 1. Okuyor sekmesi
    val activeBooks = helper.resolveActiveReadingBooks(books, studentId)
    assertEquals(listOf("b1"), activeBooks.map { it.id })

    // 2. Okuma geçmişi Türkçe arama & sıralama
    val historyByTurkishQuery = helper.filterAndSortHistory(records, "şerm", com.example.util.ParentHistorySortOrder.NEWEST)
    assertEquals(listOf("r2"), historyByTurkishQuery.map { it.id })

    val historyByPages = helper.filterAndSortHistory(records, "", com.example.util.ParentHistorySortOrder.MOST_PAGES)
    assertEquals(listOf("r2", "r1"), historyByPages.map { it.id })

    // 3. Sınıf kitaplığı KVKK durumları & sayıları
    assertEquals(com.example.util.ParentBookStatus.MY_CHILD_READING, helper.resolveBookStatus(books[0], studentId, records))
    assertEquals(com.example.util.ParentBookStatus.COMPLETED_BY_CHILD, helper.resolveBookStatus(books[1], studentId, records))
    assertEquals(com.example.util.ParentBookStatus.BORROWED_BY_OTHER, helper.resolveBookStatus(books[2], studentId, records))
    assertEquals(com.example.util.ParentBookStatus.ON_SHELF, helper.resolveBookStatus(books[3], studentId, records))

    val counts = helper.computeInventoryCounts(books, studentId, records)
    assertEquals(4, counts.all)
    assertEquals(2, counts.onShelf)
    assertEquals(1, counts.completedByChild)
    assertEquals(2, counts.borrowed)

    // 4. Demirbaş no (#12) ve Türkçe karakter ('ışık') araması + durum filtresi
    val byRegNo = helper.filterInventoryBooks(books, studentId, records, "#12", com.example.util.ParentInventoryFilter.BORROWED)
    assertEquals(listOf("b1"), byRegNo.map { it.id })

    val byTurkishI = helper.filterInventoryBooks(books, studentId, records, "ışık", com.example.util.ParentInventoryFilter.ON_SHELF)
    assertEquals(listOf("b4"), byTurkishI.map { it.id })
  }

  @Test
  fun testChatEmojiHelperInsertionBackspaceAndCategories() {
    val helper = com.example.util.ChatEmojiHelper

    // 1. Sona emoji ekleme
    val (endText, endCursor) = helper.insertEmojiAtSelection("Merhaba", 7, 7, "😊")
    assertEquals("Merhaba😊", endText)
    assertEquals(7 + "😊".length, endCursor)

    // 2. Cümlenin ortasındaki imleç konumuna emoji ekleme
    val (midText, midCursor) = helper.insertEmojiAtSelection("Merhaba velim", 7, 7, " 👋")
    assertEquals("Merhaba 👋 velim", midText)
    assertEquals(7 + " 👋".length, midCursor)

    // 3. Seçili metni emoji ile değiştirme
    val (repText, repCursor) = helper.insertEmojiAtSelection("Harika [x] oldu", 7, 10, "⭐")
    assertEquals("Harika ⭐ oldu", repText)
    assertEquals(7 + "⭐".length, repCursor)

    // 4. Bileşik emoji (surrogate / variation selector) tek hamlede silinir
    val sampleWithEmoji = "Tebrikler 🎉"
    val (afterEmojiBackspace, afterCursor) = helper.deleteGraphemeBeforeCursor(
      sampleWithEmoji,
      sampleWithEmoji.length,
      sampleWithEmoji.length
    )
    assertEquals("Tebrikler ", afterEmojiBackspace)
    assertEquals("Tebrikler ".length, afterCursor)

    // 5. Kalp + variation selector silme
    val heartSample = "Teşekkürler ❤️"
    val (afterHeartDelete, _) = helper.deleteGraphemeBeforeCursor(
      heartSample,
      heartSample.length,
      heartSample.length
    )
    assertEquals("Teşekkürler ", afterHeartDelete)

    // 6. Boş metinde veya baştaki imleçte güvenli kalır
    val (emptyResult, emptyCursor) = helper.deleteGraphemeBeforeCursor("", 0, 0)
    assertEquals("", emptyResult)
    assertEquals(0, emptyCursor)

    // 7. Tüm kategoriler dolu ve benzersiz
    assertTrue(helper.defaultRecentEmojis.isNotEmpty())
    helper.categoryEmojis.values.forEach { list ->
      assertTrue(list.isNotEmpty())
      assertEquals(list.size, list.distinct().size)
    }
  }

  @Test
  fun testChatFeatureHelperQuietHoursAndScheduling() {
    val helper = com.example.util.ChatFeatureHelper

    val calEvening = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 14, 21, 15, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    assertTrue(helper.isQuietHours(calEvening.timeInMillis))

    // Evening 21:15 -> next 08:30 must be tomorrow 08:30
    val nextFromEvening = helper.nextTargetSlotMillis(8, 30, calEvening.timeInMillis)
    val calTargetEvening = java.util.Calendar.getInstance().apply { timeInMillis = nextFromEvening }
    assertEquals(15, calTargetEvening.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(8, calTargetEvening.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(30, calTargetEvening.get(java.util.Calendar.MINUTE))
    assertEquals("Yarın 08:30", helper.formatScheduledLabel(nextFromEvening, calEvening.timeInMillis))

    // Early morning 07:00 -> quiet hours, next 08:30 is today 08:30
    val calEarly = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 14, 7, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    assertTrue(helper.isQuietHours(calEarly.timeInMillis))
    val nextFromEarly = helper.nextTargetSlotMillis(8, 30, calEarly.timeInMillis)
    val calTargetEarly = java.util.Calendar.getInstance().apply { timeInMillis = nextFromEarly }
    assertEquals(14, calTargetEarly.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(8, calTargetEarly.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(30, calTargetEarly.get(java.util.Calendar.MINUTE))
    assertEquals("Bugün 08:30", helper.formatScheduledLabel(nextFromEarly, calEarly.timeInMillis))

    // Daytime 14:00 -> not quiet hours
    val calDay = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 14, 14, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    assertFalse(helper.isQuietHours(calDay.timeInMillis))

    // Presets check
    val presets = helper.buildSchedulePresets(calEvening.timeInMillis)
    assertEquals(3, presets.size)
    assertEquals("morning_0830", presets[0].id)
    assertTrue(presets[0].isRecommended)
    assertTrue(presets[0].title.contains("08:30"))
  }

  @Test
  fun testChatFeatureHelperReactionsAndParticipantKeys() {
    val helper = com.example.util.ChatFeatureHelper

    assertEquals("teacher", helper.reactionParticipantKey(viewerIsTeacher = true, userEmail = "t@biriz.app", studentId = "s1"))
    assertEquals("parent_veli_bir@gmail_com", helper.reactionParticipantKey(viewerIsTeacher = false, userEmail = "Veli.Bir@Gmail.com ", studentId = "s1"))
    assertEquals("parent_s1", helper.reactionParticipantKey(viewerIsTeacher = false, userEmail = "veli@biriz.app", studentId = "s1"))

    // 1. Add reaction
    val (afterAdd, writtenAdd) = helper.toggleReaction(emptyMap(), "teacher", "👍")
    assertEquals("👍", writtenAdd)
    assertEquals(mapOf("teacher" to "👍"), afterAdd)

    // 2. Switch emoji
    val (afterSwitch, writtenSwitch) = helper.toggleReaction(afterAdd, "teacher", "❤️")
    assertEquals("❤️", writtenSwitch)
    assertEquals(mapOf("teacher" to "❤️"), afterSwitch)

    // 3. Second participant reacts with ❤️, check summary aggregation
    val (withParent, _) = helper.toggleReaction(afterSwitch, "parent_veli_bir_gmail_com", "❤️")
    val (withSecondParent, _) = helper.toggleReaction(withParent, "parent_veli_iki_gmail_com", "👀")
    val summary = helper.summarizeReactions(withSecondParent)
    assertEquals(listOf("❤️" to 2, "👀" to 1), summary)

    // 4. Toggle off existing emoji -> removed from active map & returns "" tombstone
    val (afterRemove, writtenRemove) = helper.toggleReaction(withSecondParent, "teacher", "❤️")
    assertEquals("", writtenRemove)
    assertFalse(afterRemove.containsKey("teacher"))
    assertEquals(2, afterRemove.size)
  }

  @Test
  fun testScheduledMessageVisibilityAndNotificationGating() {
    val now = 1_760_000_000_000L
    val futureSchedule = now + 3_600_000L
    val pastSchedule = now - 60_000L

    val pendingMsg = com.example.data.model.ChatMessage(
      id = "m_sched_pending",
      classId = "c1",
      studentId = "s1",
      studentNumber = "101",
      studentName = "Semih",
      parentName = "Veli",
      parentEmail = "veli@example.com",
      isFromTeacher = true,
      senderName = "Cihan Öğretmen",
      text = "Yarın ödevleri unutmayalım",
      timestamp = now,
      status = com.example.data.model.MessageStatus.SENT,
      scheduledFor = futureSchedule
    )

    val dueMsg = pendingMsg.copy(id = "m_sched_due", scheduledFor = pastSchedule)

    assertTrue(pendingMsg.isPendingScheduled(now))
    assertFalse(dueMsg.isPendingScheduled(now))

    // Teacher sees both pending and due scheduled messages
    assertTrue(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = pendingMsg,
        viewerIsTeacher = true,
        viewerIsParent = false,
        currentParentEmail = "",
        clearTimestamps = emptyMap(),
        nowMillis = now
      )
    )

    // Parent does NOT see pending scheduled message, DOES see due scheduled message
    assertFalse(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = pendingMsg,
        viewerIsTeacher = false,
        viewerIsParent = true,
        currentParentEmail = "veli@example.com",
        clearTimestamps = emptyMap(),
        nowMillis = now
      )
    )
    assertTrue(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = dueMsg,
        viewerIsTeacher = false,
        viewerIsParent = true,
        currentParentEmail = "veli@example.com",
        clearTimestamps = emptyMap(),
        nowMillis = now
      )
    )

    // Pending scheduled message never generates incoming notification for parent
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = pendingMsg,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s1"),
        currentUserEmail = "veli@example.com",
        nowMillis = now
      )
    )
    assertTrue(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = dueMsg,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s1"),
        currentUserEmail = "veli@example.com",
        nowMillis = now
      )
    )
  }

  @Test
  fun testCustomDateSchedulingAndChronologicalSort() {
    val helper = com.example.util.ChatFeatureHelper

    val nowCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 14, 15, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val now = nowCal.timeInMillis

    // 1. Convert future date (25 Nov 2026) to UTC midnight and combine with 14:45 local time
    val customDayCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 25, 0, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val utcMidnight = helper.localDateToUtcMidnight(customDayCal.timeInMillis)
    val combined = helper.combineUtcDateWithLocalTime(utcMidnight, 14, 45)
    val combinedCal = java.util.Calendar.getInstance().apply { timeInMillis = combined }

    assertEquals(2026, combinedCal.get(java.util.Calendar.YEAR))
    assertEquals(java.util.Calendar.NOVEMBER, combinedCal.get(java.util.Calendar.MONTH))
    assertEquals(25, combinedCal.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(14, combinedCal.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(45, combinedCal.get(java.util.Calendar.MINUTE))

    // 2. Day option detection: Bugün (0), Yarın (1), Özel Tarih (2)
    assertEquals(0, helper.detectDayOption(now + 3_600_000L, now))
    assertEquals(1, helper.detectDayOption(now + 24 * 3_600_000L, now))
    assertEquals(2, helper.detectDayOption(combined, now))

    // 3. Label includes year when crossing year boundary
    val nextYearCal = java.util.Calendar.getInstance().apply {
      set(2027, java.util.Calendar.JANUARY, 5, 9, 15, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val nextYearLabel = helper.formatScheduledLabel(nextYearCal.timeInMillis, now)
    assertTrue("Next year label must include 2027: $nextYearLabel", nextYearLabel.contains("2027"))
    assertTrue(nextYearLabel.endsWith("09:15"))

    // 4. Chronological sort: soonest to furthest, ignoring deleted and already-due messages
    val baseMsg = com.example.data.model.ChatMessage(
      id = "base",
      classId = "c1",
      studentId = "s1",
      studentNumber = "101",
      studentName = "Semih",
      parentName = "Veli",
      isFromTeacher = true,
      senderName = "Cihan Öğretmen",
      text = "Baz"
    )
    val msgFurthest = baseMsg.copy(
      id = "m_furthest",
      text = "En uzak mesaj",
      scheduledFor = now + 72 * 3_600_000L
    )
    val msgSoonest = baseMsg.copy(
      id = "m_soonest",
      text = "En yakın mesaj",
      scheduledFor = now + 2 * 3_600_000L
    )
    val msgMiddle = baseMsg.copy(
      id = "m_middle",
      text = "Orta mesaj",
      scheduledFor = now + 18 * 3_600_000L
    )
    val msgAlreadySent = baseMsg.copy(
      id = "m_past",
      text = "İletilmiş",
      scheduledFor = now - 60_000L
    )
    val msgDeleted = baseMsg.copy(
      id = "m_del",
      text = "Silinmiş",
      scheduledFor = now + 3_600_000L,
      isDeletedForEveryone = true
    )

    val sorted = helper.sortScheduledMessagesChronologically(
      messages = listOf(msgFurthest, msgAlreadySent, msgDeleted, msgMiddle, msgSoonest),
      nowMillis = now
    )
    assertEquals(listOf("m_soonest", "m_middle", "m_furthest"), sorted.map { it.id })
  }

  @Test
  fun testBulkMessageHelperCollectionDeduplicationFilterAndPersonalization() {
    val helper = com.example.util.BulkMessageHelper
    val p1Anne = com.example.data.model.LinkedParentAccount(
      email = "Anne.Ali@example.com",
      name = "Ayşe Yılmaz"
    )
    val p1Baba = com.example.data.model.LinkedParentAccount(
      email = "baba.ali@example.com",
      name = "Mehmet Yılmaz"
    )
    val p2Veli = com.example.data.model.LinkedParentAccount(
      email = "veli.zeynep@example.com",
      name = "Fatma Kaya"
    )

    val student1 = com.example.data.model.Student(
      id = "s1",
      studentNumber = "12",
      fullName = "Ali Yılmaz",
      gender = "Erkek",
      parentInviteCode = "ABCD1234",
      linkedParents = listOf(p1Anne, p1Baba),
      parentEmail = p1Anne.email,
      parentName = p1Anne.name
    )
    val student2 = com.example.data.model.Student(
      id = "s2",
      studentNumber = "3",
      fullName = "Zeynep Kaya",
      gender = "Kız",
      parentInviteCode = "EFGH5678",
      linkedParents = listOf(p2Veli),
      parentEmail = p2Veli.email,
      parentName = p2Veli.name
    )
    val unlinkedStudent = com.example.data.model.Student(
      id = "s3",
      studentNumber = "5",
      fullName = "Can Demir",
      gender = "Erkek",
      parentInviteCode = "JKLM9012"
    )

    val students = listOf(student1, unlinkedStudent, student2)

    // 1. collectAllLinkedRecipients: sorted by student number (3 -> 12), unlinked excluded, multi-parent included
    val allRecipients = helper.collectAllLinkedRecipients(students)
    assertEquals(3, allRecipients.size)
    assertEquals("s2", allRecipients[0].student.id)
    assertEquals("veli.zeynep@example.com", allRecipients[0].parent.email)
    assertEquals("s1", allRecipients[1].student.id)
    assertEquals("Anne.Ali@example.com", allRecipients[1].parent.email)
    assertEquals("baba.ali@example.com", allRecipients[2].parent.email)

    // 2. collectPrimaryParentRecipients: 1 primary parent per linked student
    val primaryRecipients = helper.collectPrimaryParentRecipients(students)
    assertEquals(2, primaryRecipients.size)
    assertEquals(listOf("s2", "s1"), primaryRecipients.map { it.student.id })
    assertEquals("Anne.Ali@example.com", primaryRecipients[1].parent.email)

    // 3. deduplicateRecipients: ignores email case and surrounding whitespace
    val duplicateCandidate = com.example.util.BulkMessageRecipient(
      student = student1,
      parent = p1Anne.copy(email = "  anne.ali@example.com ")
    )
    val deduped = helper.deduplicateRecipients(allRecipients + duplicateCandidate)
    assertEquals(3, deduped.size)

    // 4. filterLinkedStudents: matches student number, student name, parent name, and parent email
    assertEquals(1, helper.filterLinkedStudents(students, "12").size)
    assertEquals(1, helper.filterLinkedStudents(students, "zeynep").size)
    assertEquals(1, helper.filterLinkedStudents(students, "mehmet").size)
    assertEquals(1, helper.filterLinkedStudents(students, "baba.ali").size)
    assertEquals(2, helper.filterLinkedStudents(students, "").size)

    // 5. personalizeBulkMessageText: case-insensitive {veli}, {ogrenci}, {öğrenci} + blank fallbacks
    val template = "Merhaba {VELİ}, öğrencimiz {ogrenci} ve {ÖĞRENCİ} için yarın gezi var."
    val personalized = helper.personalizeBulkMessageText(
      template = template,
      studentName = "Ali Yılmaz",
      parentName = "Ayşe Yılmaz"
    )
    assertEquals("Merhaba Ayşe Yılmaz, öğrencimiz Ali Yılmaz ve Ali Yılmaz için yarın gezi var.", personalized)

    val fallbackPersonalized = helper.personalizeBulkMessageText(
      template = "Sayın {veli}, {ogrenci} hakkında",
      studentName = "  ",
      parentName = ""
    )
    assertEquals("Sayın Değerli Velimiz, Öğrencimiz hakkında", fallbackPersonalized)
  }

  @Test
  fun testLivePresenceHelpersAndCompactDateTimeReadFormat() {
    val now = 1_763_200_000_000L

    val offlineClass = com.example.data.model.ClassRoom(
      id = "c1",
      cityName = "SİVAS",
      districtName = "MERKEZ",
      schoolName = "TEST",
      gradeLevel = 4,
      section = "D",
      teacherName = "Cihan Özel",
      teacherIsOnline = false,
      teacherLastActiveMillis = now - 5_000L
    )
    assertFalse(offlineClass.isTeacherCurrentlyActive(now))

    // Timing invariants: 4.5m write cooldown < 5m fallback heartbeat < 6m active window, 10s offline debounce
    assertEquals(300_000L, com.example.data.model.PRESENCE_FALLBACK_HEARTBEAT_INTERVAL_MS)
    assertEquals(270_000L, com.example.data.model.PRESENCE_ONLINE_WRITE_COOLDOWN_MS)
    assertEquals(360_000L, com.example.data.model.PRESENCE_ACTIVE_WINDOW_MS)
    assertEquals(10_000L, com.example.data.model.PRESENCE_BACKGROUND_OFFLINE_DEBOUNCE_MS)

    val staleClass = offlineClass.copy(
      teacherIsOnline = true,
      teacherLastActiveMillis = now - 380_000L
    )
    assertFalse(staleClass.isTeacherCurrentlyActive(now))

    val midCycleClass = offlineClass.copy(
      teacherIsOnline = true,
      teacherLastActiveMillis = now - 270_000L
    )
    assertTrue(midCycleClass.isTeacherCurrentlyActive(now))

    val connectedClass = offlineClass.copy(
      teacherIsOnline = true,
      teacherLastActiveMillis = now - 40_000L
    )
    assertTrue(connectedClass.isTeacherCurrentlyActive(now))

    val anneOnline = com.example.data.model.LinkedParentAccount(
      email = "anne@example.com",
      name = "Ayşe",
      relationship = "Anne",
      isOnline = true,
      lastActiveMillis = now - 5_000L
    )
    val babaOffline = com.example.data.model.LinkedParentAccount(
      email = "baba@example.com",
      name = "Mehmet",
      relationship = "Baba",
      isOnline = false,
      lastActiveMillis = now - 5_000L
    )
    val multiParentStudent = com.example.data.model.Student(
      id = "s1",
      studentNumber = "45",
      fullName = "Semih",
      gender = "Erkek",
      linkedParents = listOf(anneOnline, babaOffline),
      parentEmail = anneOnline.email,
      parentName = anneOnline.name,
      parentIsOnline = true,
      parentLastActiveMillis = now - 5_000L
    )
    assertTrue(multiParentStudent.isParentAccountCurrentlyActive("ANNE@example.com", now))
    assertFalse(multiParentStudent.isParentAccountCurrentlyActive("baba@example.com", now))

    val formatted = com.example.util.CommunicationPersistenceHelper.formatCompactDateTime(now)
    assertTrue(
      "Compact read format must contain date (dd.MM.yyyy) and time (HH:mm), got: $formatted",
      Regex("""\d{2}\.\d{2}\.\d{4} \d{2}:\d{2}""").matches(formatted)
    )
  }

  @Test
  fun testTeacherParentRegistrationNotificationsAndSystemHelperRouting() {
    val helper = com.example.util.ActivityNotificationHelper
    val baseline = 1_763_200_000_000L
    val sdf = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr"))
    val oldLinkedAt = sdf.format(java.util.Date(baseline - 3_600_000L))
    val postBaselineLinkedAt = sdf.format(java.util.Date(baseline + 120_000L))

    val legacyStudent = com.example.data.model.Student(
      id = "s1",
      studentNumber = "1",
      fullName = "ALİ YILMAZ",
      gender = "Erkek",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(
          email = "old@example.com",
          name = "Eski Veli",
          linkedAt = oldLinkedAt
        )
      )
    )
    val offlineJoinedStudent = com.example.data.model.Student(
      id = "s2",
      studentNumber = "2",
      fullName = "ZEYNEP KAYA",
      gender = "Kız",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(
          email = "offline@example.com",
          name = "Yeni Çevrimdışı Veli",
          linkedAt = postBaselineLinkedAt
        )
      )
    )
    val unlinkedStudent = com.example.data.model.Student(
      id = "s3",
      studentNumber = "3",
      fullName = "SEMİH ÖZEL",
      gender = "Erkek"
    )

    // 1. İlk yüklemede eski kayıt bildirim üretmez, baseline sonrası çevrimdışı katılım bildirim üretir
    val initialRes = helper.evaluateTeacherNotifications(
      previousStudents = null,
      currentStudents = listOf(legacyStudent, offlineJoinedStudent, unlinkedStudent),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline
    )
    assertEquals(1, initialRes.newNotifications.size)
    val offlineNotif = initialRes.newNotifications.first()
    assertEquals(com.example.data.model.NotificationType.PARENT_REGISTRATION, offlineNotif.type)
    assertEquals("SINIF_LISTESI", offlineNotif.targetSubPageName)
    assertEquals("s2", offlineNotif.targetId)
    assertTrue(offlineNotif.message.contains("Yeni Çevrimdışı Veli"))
    assertTrue(offlineNotif.message.contains("2 ZEYNEP KAYA"))

    // 2. Canlı katılım gerçekleştiğinde (unlinkedStudent -> yeni veli) anında bildirim üretilir
    val liveJoinedStudent = unlinkedStudent.copy(
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(
          email = "canli@example.com",
          name = "Cihan Veli",
          linkedAt = postBaselineLinkedAt
        )
      )
    )
    val liveRes = helper.evaluateTeacherNotifications(
      previousStudents = listOf(legacyStudent, offlineJoinedStudent, unlinkedStudent),
      currentStudents = listOf(legacyStudent, offlineJoinedStudent, liveJoinedStudent),
      seenEventKeys = initialRes.updatedSeenKeys,
      baselineTimestampMs = baseline
    )
    assertEquals(1, liveRes.newNotifications.size)
    assertEquals("s3", liveRes.newNotifications.first().targetId)
    assertTrue(liveRes.newNotifications.first().message.contains("Cihan Veli"))

    // 3. Yalnızca online/presence değişiminde tekrar bildirim üretilmez
    val presenceOnlyStudent = liveJoinedStudent.copy(
      parentIsOnline = true,
      parentLastActiveMillis = baseline + 500_000L
    )
    val repeatRes = helper.evaluateTeacherNotifications(
      previousStudents = listOf(legacyStudent, offlineJoinedStudent, liveJoinedStudent),
      currentStudents = listOf(legacyStudent, offlineJoinedStudent, presenceOnlyStudent),
      seenEventKeys = liveRes.updatedSeenKeys,
      baselineTimestampMs = baseline
    )
    assertTrue(repeatRes.newNotifications.isEmpty())

    // 4. Veli bağlantısı kaldırıldığında ayrılma bildirimi üretilir ve sonra yeniden bağlanırsa tekrar katılım bildirimi üretilir
    val unlinkedAgainRes = helper.evaluateTeacherNotifications(
      previousStudents = listOf(legacyStudent, offlineJoinedStudent, presenceOnlyStudent),
      currentStudents = listOf(legacyStudent, offlineJoinedStudent, unlinkedStudent),
      seenEventKeys = repeatRes.updatedSeenKeys,
      baselineTimestampMs = baseline
    )
    assertEquals(1, unlinkedAgainRes.newNotifications.size)
    assertTrue(unlinkedAgainRes.newNotifications.first().title.contains("Veli Bağlantısı Kaldırıldı"))

    val rejoinedRes = helper.evaluateTeacherNotifications(
      previousStudents = listOf(legacyStudent, offlineJoinedStudent, unlinkedStudent),
      currentStudents = listOf(legacyStudent, offlineJoinedStudent, liveJoinedStudent),
      seenEventKeys = unlinkedAgainRes.updatedSeenKeys,
      baselineTimestampMs = baseline
    )
    assertEquals(1, rejoinedRes.newNotifications.size)

    // 5. Sistem bildirim kanalları ve çakışmayan bildirim ID aralığı doğrulaması
    val sysHelper = com.example.util.SystemActivityNotificationHelper
    assertEquals(
      sysHelper.CHANNEL_ANNOUNCEMENTS_ID,
      sysHelper.channelIdForType(com.example.data.model.NotificationType.ANNOUNCEMENT)
    )
    assertEquals(
      sysHelper.CHANNEL_PARENT_REG_ID,
      sysHelper.channelIdForType(com.example.data.model.NotificationType.PARENT_REGISTRATION)
    )
    assertEquals(
      sysHelper.CHANNEL_ACTIVITIES_ID,
      sysHelper.channelIdForType(com.example.data.model.NotificationType.STAR_REWARD)
    )
    assertEquals(
      sysHelper.CHANNEL_ACTIVITIES_ID,
      sysHelper.channelIdForType(com.example.data.model.NotificationType.SCHEDULE)
    )
    val sysId = sysHelper.notificationIdForKey(liveRes.newNotifications.first().id)
    assertTrue("System activity notification ID must avoid update/chat ranges: $sysId", sysId >= 15000)
  }

  @Test
  fun testNotificationPreferencesMappingAndRoleFiltering() {
    val prefHelper = com.example.util.NotificationPreferencesHelper
    val parentCats = com.example.util.NotificationCategory.categoriesForRole(com.example.data.model.UserRole.PARENT)
    val teacherCats = com.example.util.NotificationCategory.categoriesForRole(com.example.data.model.UserRole.TEACHER)

    assertTrue(parentCats.contains(com.example.util.NotificationCategory.SCHEDULE_AND_CLASSROOM))
    assertTrue(parentCats.contains(com.example.util.NotificationCategory.STAR_REWARDS))
    assertFalse(parentCats.contains(com.example.util.NotificationCategory.PARENT_REGISTRATIONS))
    assertFalse(parentCats.contains(com.example.util.NotificationCategory.SCHEDULED_DELIVERY_CONFIRM))

    assertTrue(teacherCats.contains(com.example.util.NotificationCategory.PARENT_REGISTRATIONS))
    assertTrue(teacherCats.contains(com.example.util.NotificationCategory.SCHEDULED_DELIVERY_CONFIRM))
    assertFalse(teacherCats.contains(com.example.util.NotificationCategory.STAR_REWARDS))
    assertFalse(teacherCats.contains(com.example.util.NotificationCategory.SCHEDULE_AND_CLASSROOM))

    val reactionNotif = com.example.data.model.BirizNotification(
      id = "msg_react_m1_u2_100",
      title = "Mesajınıza Tepki Geldi",
      message = "👍",
      timestamp = 100L,
      type = com.example.data.model.NotificationType.MESSAGE,
      targetSubPageName = "COMMUNICATION",
      isRead = false
    )
    val schedConfirmNotif = com.example.data.model.BirizNotification(
      id = "sched_confirm_sc1",
      title = "Planlanan Mesaj İletildi",
      message = "Veliye iletildi",
      timestamp = 100L,
      type = com.example.data.model.NotificationType.MESSAGE,
      targetSubPageName = "COMMUNICATION",
      isRead = false
    )
    val schedNotif = com.example.data.model.BirizNotification(
      id = "notif_sched_1",
      title = "Ders Programı Güncellendi",
      message = "Güncellendi",
      timestamp = 100L,
      type = com.example.data.model.NotificationType.SCHEDULE,
      targetSubPageName = "SCHEDULE",
      isRead = false
    )
    val seatingNotif = schedNotif.copy(id = "notif_seat_1", type = com.example.data.model.NotificationType.SEATING, targetSubPageName = "SEATING")
    val groupNotif = schedNotif.copy(id = "notif_group_1", type = com.example.data.model.NotificationType.GROUP, targetSubPageName = "HOME")

    assertEquals(com.example.util.NotificationCategory.MESSAGE_REACTIONS, prefHelper.categoryForNotification(reactionNotif))
    assertEquals(com.example.util.NotificationCategory.SCHEDULED_DELIVERY_CONFIRM, prefHelper.categoryForNotification(schedConfirmNotif))
    assertEquals(com.example.util.NotificationCategory.SCHEDULE_AND_CLASSROOM, prefHelper.categoryForNotification(schedNotif))
    assertEquals(com.example.util.NotificationCategory.SCHEDULE_AND_CLASSROOM, prefHelper.categoryForNotification(seatingNotif))
    assertEquals(com.example.util.NotificationCategory.SCHEDULE_AND_CLASSROOM, prefHelper.categoryForNotification(groupNotif))

    val customPrefs = prefHelper.defaultPreferences().toMutableMap().apply {
      put(com.example.util.NotificationCategory.MESSAGE_REACTIONS.key, false)
      put(com.example.util.NotificationCategory.SCHEDULE_AND_CLASSROOM.key, false)
    }
    assertFalse(prefHelper.isNotificationEnabled(customPrefs, reactionNotif))
    assertFalse(prefHelper.isNotificationEnabled(customPrefs, schedNotif))
    assertTrue(prefHelper.isNotificationEnabled(customPrefs, schedConfirmNotif))
  }

  @Test
  fun testNewParentAndTeacherActivityNotificationTriggers() {
    val helper = com.example.util.ActivityNotificationHelper
    val baseline = 1_763_200_000_000L
    val now = baseline + 16L * 24L * 60L * 60_000L

    val student = com.example.data.model.Student(
      id = "std_1",
      studentNumber = "45",
      fullName = "Semih Ahmet",
      gender = "Erkek"
    )
    val otherStudent = com.example.data.model.Student(
      id = "std_2",
      studentNumber = "12",
      fullName = "Zeynep Demir",
      gender = "Kız"
    )

    val prevSnapshot = com.example.util.ActivityNotificationHelper.ActivitySnapshot(
      announcements = emptyList(),
      starRecords = listOf(
        com.example.data.model.StarRewardRecord(
          id = "sr_init",
          classId = "c1",
          studentId = "std_1",
          studentName = "Semih Ahmet",
          studentNumber = "45",
          categoryId = "cat1",
          categoryName = "Katılım",
          starCount = 22,
          note = "Derse aktif katılım",
          timestamp = baseline - 5_000L
        )
      ),
      books = listOf(
        com.example.data.model.Book(
          id = "b_overdue",
          registrationNo = 7,
          name = "Şeker Portakalı",
          author = "Vasconcelos",
          pageCount = 180,
          status = "Okunuyor",
          activeAssignments = listOf(
            com.example.data.model.ActiveAssignment(
              studentId = "std_1",
              studentName = "Semih Ahmet",
              assignmentDate = now - (16L * 24L * 60L * 60_000L)
            )
          ),
          updatedAt = baseline - 5_000L
        )
      ),
      tournaments = listOf(
        com.example.data.model.Tournament(
          id = "t1",
          classRoomId = "c1",
          name = "Mangala Ligi",
          type = com.example.data.model.TournamentType.LIG,
          participants = listOf("std_1", "std_2"),
          createdAt = baseline - 5_000L,
          updatedAt = baseline - 5_000L
        )
      ),
      matchesByTournament = mapOf("t1" to emptyList()),
      students = listOf(student, otherStudent),
      scheduleConfig = com.example.data.model.ScheduleConfig(isConfigured = true, dailyLessonCount = 6),
      scheduleLessons = listOf(
        com.example.data.model.ScheduleLesson(dayOfWeek = "PZT", lessonIndex = 1, subjectName = "Matematik")
      ),
      scheduleUpdatedAtMs = baseline - 5_000L,
      seatingPlanState = com.example.data.model.SeatingPlanState(
        assignments = mapOf("g0-r0-s0" to "std_1")
      ),
      seatingUpdatedAtMs = baseline - 5_000L,
      groupMakerState = com.example.data.model.GroupMakerState(
        groups = listOf(
          com.example.data.model.GroupTeam(
            id = "grp_1",
            name = "Bilim Takımı",
            studentIds = listOf("std_1", "std_2"),
            leaderStudentId = "std_2"
          )
        )
      ),
      groupsUpdatedAtMs = baseline - 5_000L,
      hasSchedule = true,
      hasSeating = true,
      hasGroups = true
    )

    val seedRes = helper.evaluateParentNotifications(
      previous = null,
      current = prevSnapshot,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = baseline - 1_000L
    )

    val announcementWithPoll = com.example.data.model.Announcement(
      id = "ann_poll",
      classId = "c1",
      title = "Müze Gezisi",
      content = "Katılım durumunuzu işaretleyiniz.",
      createdAt = now,
      updatedAt = now,
      deliveredToParentNames = listOf("Veli 1", "Veli 2"),
      readReceipts = mapOf("Veli 1" to now, "Veli 2" to now),
      poll = com.example.data.model.AnnouncementPoll(
        id = "p1",
        question = "Gidiş saati uygun mu?",
        options = listOf(
          com.example.data.model.PollOption(
            id = "o1",
            text = "Evet",
            voterParentNames = listOf("Veli 1", "Veli 2")
          )
        )
      )
    )

    val updatedSnapshot = prevSnapshot.copy(
      announcements = listOf(announcementWithPoll),
      starRecords = prevSnapshot.starRecords + listOf(
        com.example.data.model.StarRewardRecord(
          id = "sr_plus5",
          classId = "c1",
          studentId = "std_1",
          studentName = "Semih Ahmet",
          studentNumber = "45",
          categoryId = "cat1",
          categoryName = "Ödev",
          starCount = 5,
          note = "Ödev eksiksiz tamamlandı",
          timestamp = now
        ),
        com.example.data.model.StarRewardRecord(
          id = "sr_minus2",
          classId = "c1",
          studentId = "std_1",
          studentName = "Semih Ahmet",
          studentNumber = "45",
          categoryId = "cat_warn",
          categoryName = "Sınıf Düzeni",
          starCount = -2,
          note = "Dersi bölme uyarısı",
          timestamp = now + 100L
        )
      ),
      matchesByTournament = mapOf(
        "t1" to listOf(
          com.example.data.model.TournamentMatch(
            id = "m_next",
            tournamentId = "t1",
            round = 1,
            matchCode = "L1-M1",
            player1Id = "std_1",
            player1Name = "Semih Ahmet",
            player2Id = "std_2",
            player2Name = "Zeynep Demir",
            status = "pending",
            createdAt = now
          )
        )
      ),
      scheduleLessons = listOf(
        com.example.data.model.ScheduleLesson(dayOfWeek = "PZT", lessonIndex = 1, subjectName = "Fen Bilimleri")
      ),
      scheduleUpdatedAtMs = now,
      seatingPlanState = com.example.data.model.SeatingPlanState(
        assignments = mapOf("g1-r2-s0" to "std_1")
      ),
      seatingUpdatedAtMs = now,
      groupMakerState = com.example.data.model.GroupMakerState(
        groups = listOf(
          com.example.data.model.GroupTeam(
            id = "grp_1",
            name = "Bilim Takımı",
            studentIds = listOf("std_1", "std_2"),
            leaderStudentId = "std_1"
          )
        )
      ),
      groupsUpdatedAtMs = now
    )

    val parentRes = helper.evaluateParentNotifications(
      previous = prevSnapshot,
      current = updatedSnapshot,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = seedRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now
    )

    val parentTitles = parentRes.newNotifications.map { it.title }
    assertTrue(parentRes.newNotifications.any { it.message.contains("Anket: Gidiş saati uygun mu?") })
    assertTrue(parentTitles.any { it.contains("-2 Yıldız (Uyarı)") })
    assertTrue(parentTitles.any { it.contains("25 Yıldız Barajına Ulaştı") })
    assertFalse(parentTitles.any { it.contains("Kitap İade Hatırlatması") })
    assertTrue(parentTitles.any { it.contains("Sıradaki Turnuva Maçı Belli Oldu") })
    assertTrue(parentRes.newNotifications.any { it.type == com.example.data.model.NotificationType.SCHEDULE })
    assertTrue(parentRes.newNotifications.any { it.type == com.example.data.model.NotificationType.SEATING && it.message.contains("2. Grup • 3. Sıra") })
    assertTrue(parentRes.newNotifications.any { it.type == com.example.data.model.NotificationType.GROUP && it.title.contains("Grup Lideri Seçildi") })

    val prevAnnPartial = announcementWithPoll.copy(
      readReceipts = mapOf("Veli 1" to now),
      poll = announcementWithPoll.poll!!.copy(
        options = listOf(com.example.data.model.PollOption(id = "o1", text = "Evet", voterParentNames = listOf("Veli 1")))
      )
    )
    val teacherOpRes = helper.evaluateTeacherOperationalNotifications(
      previousAnnouncements = listOf(prevAnnPartial),
      currentAnnouncements = updatedSnapshot.announcements,
      books = updatedSnapshot.books,
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now
    )
    val teacherTitles = teacherOpRes.newNotifications.map { it.title }
    assertTrue(teacherTitles.any { it.contains("Duyuru Tüm Velilerce Okundu") })
    assertTrue(teacherTitles.any { it.contains("Anket Oylaması Tamamlandı") })
    assertFalse(teacherTitles.any { it.contains("İadesi Geciken Kitaplar") })
  }

  @Test
  fun testSecondParentSecurityAlertLifecycle() {
    val helper = com.example.util.ActivityNotificationHelper
    val baseline = 1_763_200_000_000L
    val now = baseline + 10_000L

    val selfParent = com.example.data.model.LinkedParentAccount(
      email = "anne@example.com",
      name = "Ayşe Anne",
      linkedAt = "Bağlandı"
    )
    val secondParent = com.example.data.model.LinkedParentAccount(
      email = "baba@example.com",
      name = "Mehmet Baba",
      linkedAt = "15 Kasım 2026, 14:30"
    )
    val legacyOtherParent = com.example.data.model.LinkedParentAccount(
      email = "eski@example.com",
      name = "Eski Veli",
      linkedAt = "Bağlandı"
    )

    val initialStudent = com.example.data.model.Student(
      id = "std_1",
      studentNumber = "10",
      fullName = "Ali Yılmaz",
      gender = "Erkek",
      parentEmail = selfParent.email,
      parentName = selfParent.name,
      linkedParents = listOf(selfParent, legacyOtherParent)
    )
    val initialSnap = com.example.util.ActivityNotificationHelper.ActivitySnapshot(
      students = listOf(initialStudent)
    )

    // Cold-start with legacy "Bağlandı" must NOT fire a security alert, nor for self email
    val coldRes = helper.evaluateParentNotifications(
      previous = null,
      current = initialSnap,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now,
      currentUserEmail = "anne@example.com"
    )
    assertTrue(
      "Legacy Bağlandı entry should not false-trigger on cold start",
      coldRes.newNotifications.none { it.id.startsWith("notif_parent_sec_link_") }
    )

    // Live transition when a second parent links via code
    val updatedStudent = initialStudent.copy(
      linkedParents = listOf(selfParent, legacyOtherParent, secondParent)
    )
    val liveRes = helper.evaluateParentNotifications(
      previous = initialSnap,
      current = initialSnap.copy(students = listOf(updatedStudent)),
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = coldRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 5_000L,
      currentUserEmail = "anne@example.com"
    )
    val secAlerts = liveRes.newNotifications.filter { it.id.startsWith("notif_parent_sec_link_") }
    assertEquals(1, secAlerts.size)
    assertTrue(secAlerts.first().title.contains("İkinci Veli Bağlantısı Algılandı"))
    assertTrue(secAlerts.first().message.contains("Mehmet Baba"))
    assertTrue(secAlerts.first().message.contains("baba@example.com"))

    // Duplicate check must not re-fire
    val repeatRes = helper.evaluateParentNotifications(
      previous = initialSnap.copy(students = listOf(updatedStudent)),
      current = initialSnap.copy(students = listOf(updatedStudent)),
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = liveRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 8_000L,
      currentUserEmail = "anne@example.com"
    )
    assertTrue(repeatRes.newNotifications.none { it.id.startsWith("notif_parent_sec_link_") })

    // Unlink then re-link should fire again
    val unlinkedSnap = initialSnap.copy(
      students = listOf(initialStudent.copy(linkedParents = listOf(selfParent, legacyOtherParent)))
    )
    val unlinkRes = helper.evaluateParentNotifications(
      previous = initialSnap.copy(students = listOf(updatedStudent)),
      current = unlinkedSnap,
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = repeatRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 12_000L,
      currentUserEmail = "anne@example.com"
    )
    val relinkRes = helper.evaluateParentNotifications(
      previous = unlinkedSnap,
      current = initialSnap.copy(students = listOf(updatedStudent)),
      linkedStudentIds = setOf("std_1"),
      seenEventKeys = unlinkRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 15_000L,
      currentUserEmail = "anne@example.com"
    )
    assertEquals(1, relinkRes.newNotifications.count { it.id.startsWith("notif_parent_sec_link_") })
  }

  @Test
  fun testQuietHoursEvaluationAndBypass() {
    val helper = com.example.util.NotificationPreferencesHelper
    val overnightCfg = com.example.util.QuietHoursConfig(
      enabled = true,
      startHour = 22,
      startMinute = 0,
      endHour = 8,
      endMinute = 0
    )

    fun calAt(dayOffset: Int, hour: Int, min: Int): Long {
      return java.util.Calendar.getInstance().apply {
        set(2026, java.util.Calendar.NOVEMBER, 15 + dayOffset, hour, min, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val t2315 = calAt(0, 23, 15)
    val t0330Next = calAt(1, 3, 30)
    val t1400 = calAt(0, 14, 0)

    assertTrue("23:15 should be inside 22:00-08:00", helper.isWithinQuietHours(overnightCfg, t2315))
    assertTrue("03:30 should be inside 22:00-08:00", helper.isWithinQuietHours(overnightCfg, t0330Next))
    assertFalse("14:00 should be outside 22:00-08:00", helper.isWithinQuietHours(overnightCfg, t1400))

    val expectedEndFrom2315 = calAt(1, 8, 0) + 5_000L
    assertEquals(expectedEndFrom2315, helper.nextQuietHoursEndMillis(overnightCfg, t2315))

    val expectedEndFrom0330 = calAt(1, 8, 0) + 5_000L
    assertEquals(expectedEndFrom0330, helper.nextQuietHoursEndMillis(overnightCfg, t0330Next))

    // Security & App Update must bypass quiet hours; routine notifications must defer inside quiet hours
    val routineStar = com.example.data.model.BirizNotification(
      id = "star_1",
      title = "Yeni Yıldız",
      message = "+3 Yıldız",
      type = com.example.data.model.NotificationType.STAR_REWARD,
      targetSubPageName = "STARS"
    )
    val securityAlert = com.example.data.model.BirizNotification(
      id = "notif_parent_sec_link_std_1_baba@example.com",
      title = "🔐 İkinci Veli Bağlantısı Algılandı",
      message = "Yeni veli bağlandı",
      type = com.example.data.model.NotificationType.PARENT_REGISTRATION,
      targetSubPageName = "HOME"
    )
    val appUpdateAlert = com.example.data.model.BirizNotification(
      id = "app_update_1002",
      title = "Yeni Güncelleme",
      message = "v1.0.2 hazır",
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "APP_UPDATE"
    )

    assertEquals(com.example.util.NotificationCategory.PARENT_SECURITY, helper.categoryForNotification(securityAlert))
    assertTrue(helper.shouldDeferForQuietHours(overnightCfg, routineStar, t2315))
    assertFalse(helper.shouldDeferForQuietHours(overnightCfg, securityAlert, t2315))
    assertFalse(helper.shouldDeferForQuietHours(overnightCfg, appUpdateAlert, t2315))
    assertFalse(helper.shouldDeferForQuietHours(overnightCfg, routineStar, t1400))
    assertFalse(helper.shouldDeferForQuietHours(overnightCfg.copy(enabled = false), routineStar, t2315))
  }

  @Test
  fun testSmartNotificationGroupSummaryFormatting() {
    val sysHelper = com.example.util.SystemActivityNotificationHelper
    val activityItems = listOf(
      com.example.data.model.BirizNotification("a1", "Yıldız Kazandı ⭐", "Ali +5 yıldız", type = com.example.data.model.NotificationType.STAR_REWARD, targetSubPageName = "STARS"),
      com.example.data.model.BirizNotification("a2", "Kitap Ödünç 📚", "Küçük Prens", type = com.example.data.model.NotificationType.LIBRARY, targetSubPageName = "READING"),
      com.example.data.model.BirizNotification("a3", "Ders Programı 📅", "Matematik güncellendi", type = com.example.data.model.NotificationType.SCHEDULE, targetSubPageName = "SCHEDULE")
    )
    val actPayload = sysHelper.buildGroupSummaryText(activityItems, sysHelper.GROUP_KEY_ACTIVITIES, isMorningDigest = false)
    assertEquals("✨ Bugün 3 Yeni Sınıf Hareketi", actPayload.title)
    assertEquals(3, actPayload.lines.size)

    val annPayload = sysHelper.buildGroupSummaryText(activityItems.take(2), sysHelper.GROUP_KEY_ANNOUNCEMENTS, isMorningDigest = false)
    assertEquals("📢 Bugün 2 Yeni Sınıf Duyurusu", annPayload.title)

    val parentRegPayload = sysHelper.buildGroupSummaryText(activityItems.take(2), sysHelper.GROUP_KEY_PARENT_REG, isMorningDigest = false)
    assertEquals("👨‍👩‍👧 2 Yeni Veli Bağlantı Bildirimi", parentRegPayload.title)

    val morningPayload = sysHelper.buildGroupSummaryText(activityItems + activityItems.first(), sysHelper.GROUP_KEY_ACTIVITIES, isMorningDigest = true)
    assertEquals("🌅 Günaydın! Gece Gelen 4 Bildirim", morningPayload.title)
  }

  @Test
  fun testStarCategoryKitapKurduMappingAndTargetTeacherEmail() {
    assertEquals("kitap_kurdu", com.example.data.model.StarCategory.findById("cat_kitap_kurdu").id)
    assertEquals("kitap_kurdu", com.example.data.model.StarCategory.findById("kitap_kurdu").id)
    assertTrue(com.example.util.WebDataMigrationHelper.isTargetTeacherEmail("cihan.ozel10@gmail.com"))
    assertTrue(com.example.util.WebDataMigrationHelper.isTargetTeacherEmail("  CIHAN.OZEL10@gmail.com "))
    assertFalse(com.example.util.WebDataMigrationHelper.isTargetTeacherEmail("other@gmail.com"))
  }

  @Test
  fun testAppUpdateReleaseNotesTurkishAndDeduplication() {
    val raw = """
      ### 🚀 BİRİZ v1.01.41 — Yeni Güncelleme
      #### ✨ Bu Sürümde Neler Değişti?
      - **Okuma İstatistikleri Sıralaması:** Öğrenci numarasına göre doğru sıralama sağlandı.
      - **Okuma İstatistikleri Sıralaması:** Öğrenci numarasına göre doğru sıralama sağlandı.
      - fix: update library sorting
      - feat(ui): add dark mode toggle
      - **Veli Mesajları:** Yazı büyütme ve küçültme çubuğu eklendi.
      #### 📲 İndirme Seçenekleri
      - **Doğrudan APK İndir:** [Biriz.apk](https://github.com/test/repo/releases/download/v1.01.41/Biriz.apk)
    """.trimIndent()

    val items = com.example.util.AppUpdateManager.parseReleaseNotes(raw)
    assertEquals(2, items.size)
    assertEquals("Okuma İstatistikleri Sıralaması", items[0].title)
    assertEquals("Veli Mesajları", items[1].title)
  }

  @Test
  fun testFirestoreListenerHubMultiplexingAndRefCounting() {
    val hub = com.example.util.FirestoreListenerHub
    hub.clearAll()

    var upstreamCreations = 0
    var upstreamRemovals = 0
    var emitter: ((List<String>) -> Unit)? = null

    val received1 = mutableListOf<List<String>>()
    val received2 = mutableListOf<List<String>>()

    val reg1 = hub.subscribe<List<String>>(
      key = "stars:class_opt_1",
      createUpstream = { emit ->
        upstreamCreations++
        emitter = emit
        com.google.firebase.firestore.ListenerRegistration {
          upstreamRemovals++
        }
      },
      onUpdate = { received1.add(it) }
    )
    assertNotNull(reg1)
    assertEquals(1, upstreamCreations)
    assertEquals(1, hub.activeChannelCount())
    assertEquals(1, hub.subscriberCount("stars:class_opt_1"))

    // Emit initial snapshot
    emitter?.invoke(listOf("Ali:+5", "Ayşe:+3"))
    assertEquals(1, received1.size)

    // Second subscriber on the exact same channel should NOT open a second upstream listener
    // and must immediately receive the latest cached snapshot.
    val reg2 = hub.subscribe<List<String>>(
      key = "stars:class_opt_1",
      createUpstream = {
        upstreamCreations++
        com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
      },
      onUpdate = { received2.add(it) }
    )
    assertNotNull(reg2)
    assertEquals(1, upstreamCreations)
    assertEquals(2, hub.subscriberCount("stars:class_opt_1"))
    assertEquals(1, received2.size)
    assertEquals(listOf("Ali:+5", "Ayşe:+3"), received2.first())

    // Subsequent upstream emission must reach both subscribers
    emitter?.invoke(listOf("Ali:+5", "Ayşe:+3", "Can:+2"))
    assertEquals(2, received1.size)
    assertEquals(2, received2.size)

    // Removing first subscriber keeps upstream alive
    reg1?.remove()
    assertEquals(0, upstreamRemovals)
    assertEquals(1, hub.subscriberCount("stars:class_opt_1"))

    // Removing last subscriber closes upstream and cleans channel
    reg2?.remove()
    assertEquals(1, upstreamRemovals)
    assertEquals(0, hub.subscriberCount("stars:class_opt_1"))
    assertEquals(0, hub.activeChannelCount())
  }

  @Test
  fun testFirestoreListenerHubClearClassAndBlankKey() {
    val hub = com.example.util.FirestoreListenerHub
    hub.clearAll()

    val nullReg = hub.subscribe<String>(
      key = "   ",
      createUpstream = { com.google.firebase.firestore.ListenerRegistration { } },
      onUpdate = { }
    )
    assertNull(nullReg)

    var class1Removed = 0
    var class2Removed = 0

    hub.subscribe<String>(
      key = "books:class_1",
      createUpstream = { com.google.firebase.firestore.ListenerRegistration { class1Removed++ } },
      onUpdate = { }
    )
    hub.subscribe<String>(
      key = "reading:class_1",
      createUpstream = { com.google.firebase.firestore.ListenerRegistration { class1Removed++ } },
      onUpdate = { }
    )
    hub.subscribe<String>(
      key = "books:class_2",
      createUpstream = { com.google.firebase.firestore.ListenerRegistration { class2Removed++ } },
      onUpdate = { }
    )

    assertEquals(3, hub.activeChannelCount())
    hub.clearClass("class_1")
    assertEquals(2, class1Removed)
    assertEquals(0, class2Removed)
    assertEquals(1, hub.activeChannelCount())

    hub.clearAll()
    assertEquals(1, class2Removed)
    assertEquals(0, hub.activeChannelCount())
  }

  @Test
  fun testUserProfileLinkedClassroomFieldsDefaults() {
    val profile = com.example.data.model.UserProfile(
      id = "u1",
      userId = "u1",
      email = "veli@example.com",
      role = "PARENT"
    )
    assertNull(profile.linkedClassroomId)
    assertTrue(profile.linkedStudentIds.isEmpty())

    val linked = profile.copy(
      linkedClassroomId = "c_3a",
      linkedStudentIds = listOf("s1", "s2")
    )
    assertEquals("c_3a", linked.linkedClassroomId)
    assertEquals(2, linked.linkedStudentIds.size)
  }

  @Test
  fun testScheduleLiveLessonOnlyMatchesCurrentWeekdayAndDefaultDay() {
    val helper = com.example.util.ScheduleHelper
    val config = com.example.data.model.ScheduleConfig(
      dailyLessonCount = 6,
      firstLessonStartTime = "08:30",
      lessonDurationMinutes = 40,
      recessDurations = listOf(15, 15, 10, 15, 15),
      isLunchBreakActive = true,
      lunchAfterLessonIndex = 4,
      lunchDurationMinutes = 50
    )
    val allLessons = helper.generateDefaultWeeklySchedule()

    // Thursday (19 Nov 2026) at 09:40 -> 2. Ders (09:25 - 10:05) is active with 25 min remaining
    val thursdayCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 19, 9, 40, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    assertEquals("PER", helper.getTodayScheduleDayKey(thursdayCal))
    assertEquals("PER", helper.getDefaultScheduleDayKey(thursdayCal))

    val liveStatus = helper.calculateLiveScheduleStatus(config, allLessons, thursdayCal)
    assertTrue(liveStatus.isLive)
    assertEquals("PER", liveStatus.activeDayKey)
    assertEquals(2, liveStatus.activeLessonIndex)
    assertEquals(25, liveStatus.remainingMinutes)

    // ONLY Thursday's 2nd lesson must be live; other days' 2nd lessons must NOT be live
    assertTrue(helper.isLessonLiveForSelectedDay(liveStatus, "PER", 2))
    assertFalse(helper.isLessonLiveForSelectedDay(liveStatus, "PER", 1))
    assertFalse(helper.isLessonLiveForSelectedDay(liveStatus, "PZT", 2))
    assertFalse(helper.isLessonLiveForSelectedDay(liveStatus, "SAL", 2))
    assertFalse(helper.isLessonLiveForSelectedDay(liveStatus, "ÇAR", 2))
    assertFalse(helper.isLessonLiveForSelectedDay(liveStatus, "CUM", 2))

    // Recess on Thursday at 09:15 (09:10 - 09:25) -> ONLY Thursday's 1st recess is live
    val thursdayRecessCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 19, 9, 15, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val recessStatus = helper.calculateLiveScheduleStatus(config, allLessons, thursdayRecessCal)
    assertTrue(helper.isRecessLiveForSelectedDay(recessStatus, "PER", 1))
    assertFalse(helper.isRecessLiveForSelectedDay(recessStatus, "PZT", 1))

    // Lunch on Thursday at 12:10 (11:50 - 12:40) -> ONLY Thursday's lunch is live
    val thursdayLunchCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 19, 12, 10, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val lunchStatus = helper.calculateLiveScheduleStatus(config, allLessons, thursdayLunchCal)
    assertTrue(helper.isLunchLiveForSelectedDay(lunchStatus, "PER"))
    assertFalse(helper.isLunchLiveForSelectedDay(lunchStatus, "CUM"))

    // Weekend (Saturday, 21 Nov 2026) -> default day falls back to PZT and nothing is live
    val saturdayCal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 21, 9, 40, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    assertNull(helper.getTodayScheduleDayKey(saturdayCal))
    assertEquals("PZT", helper.getDefaultScheduleDayKey(saturdayCal))
    val weekendStatus = helper.calculateLiveScheduleStatus(config, allLessons, saturdayCal)
    assertFalse(weekendStatus.isLive)
    assertFalse(helper.isLessonLiveForSelectedDay(weekendStatus, "PZT", 2))
  }

  @Test
  fun testSmartBoardPeriodStarTotalsTodayWeekAllTime() {
    // Reference moment: Thursday, 19 Nov 2026 14:00 (Week started Monday 16 Nov 2026 00:00)
    fun calAt(dayOfMonth: Int, hour: Int, min: Int): Long {
      return java.util.Calendar.getInstance().apply {
        set(2026, java.util.Calendar.NOVEMBER, dayOfMonth, hour, min, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val now = calAt(19, 14, 0)
    val records = listOf(
      // Today (Thu Nov 19, 10:00) -> counts in today, week, all-time
      com.example.data.model.StarRewardRecord(
        id = "r1", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "mat", categoryName = "Matematik", starCount = 4, note = "", timestamp = calAt(19, 10, 0)
      ),
      // Earlier this week (Mon Nov 16, 09:00) -> counts in week & all-time, NOT today
      com.example.data.model.StarRewardRecord(
        id = "r2", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "tur", categoryName = "Türkçe", starCount = 6, note = "", timestamp = calAt(16, 9, 0)
      ),
      // Previous week (Sun Nov 15, 18:00) -> counts ONLY in all-time
      com.example.data.model.StarRewardRecord(
        id = "r3", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "fen", categoryName = "Fen", starCount = 10, note = "", timestamp = calAt(15, 18, 0)
      ),
      // Student s2 today only
      com.example.data.model.StarRewardRecord(
        id = "r4", classId = "c1", studentId = "s2", studentName = "Ayşe", studentNumber = "2",
        categoryId = "mat", categoryName = "Matematik", starCount = 7, note = "", timestamp = calAt(19, 11, 30)
      )
    )

    val (todayMap, weekMap, allMap) = com.example.util.SmartBoardHelper.calculatePeriodStarTotals(
      starRecords = records,
      nowMillis = now
    )

    assertEquals(4, todayMap["s1"])
    assertEquals(10, weekMap["s1"])
    assertEquals(20, allMap["s1"])

    assertEquals(7, todayMap["s2"])
    assertEquals(7, weekMap["s2"])
    assertEquals(7, allMap["s2"])
  }

  @Test
  fun testSmartBoardDailyNotePayloadSanitizationAndClear() {
    val payload = com.example.util.SmartBoardHelper.buildDailyNotePayload(
      label = "   ",
      text = "   Yarın   resim defteri\nve sulu boya getirilecek   ",
      updatedAt = 123456L
    )
    assertEquals("Günün Notu", payload["label"])
    assertEquals("Yarın resim defteri ve sulu boya getirilecek", payload["text"])
    assertEquals(123456L, payload["updatedAt"])

    val longText = "A".repeat(250)
    val capped = com.example.util.SmartBoardHelper.buildDailyNotePayload(
      label = "Ödev",
      text = longText,
      updatedAt = 999L
    )
    assertEquals("Ödev", capped["label"])
    assertEquals(com.example.util.SmartBoardHelper.MAX_DAILY_NOTE_LENGTH, (capped["text"] as String).length)

    val cleared = com.example.util.SmartBoardHelper.buildDailyNotePayload(
      label = "Günün Notu",
      text = "   ",
      updatedAt = 1000L
    )
    assertEquals("", cleared["text"])
  }

  @Test
  fun testTeacherParentNotificationDeferralAndEffectiveDelivery() {
    fun millisAt(dayOfMonth: Int, hour: Int, minute: Int): Long {
      return java.util.Calendar.getInstance().apply {
        set(2026, java.util.Calendar.NOVEMBER, dayOfMonth, hour, minute, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val personalOff = com.example.util.QuietHoursConfig(enabled = false)
    val teacherDeferral = com.example.util.ParentNotificationDeferralConfig(
      enabled = true,
      startHour = 21,
      startMinute = 0,
      deliverHour = 10,
      deliverMinute = 0
    )

    val starNotif = com.example.data.model.BirizNotification(
      id = "star_1",
      title = "Yıldız Kazandı",
      message = "+2 yıldız eklendi",
      timestamp = millisAt(19, 23, 30),
      type = com.example.data.model.NotificationType.STAR_REWARD,
      targetSubPageName = "STARS"
    )
    val announcementNotif = com.example.data.model.BirizNotification(
      id = "ann_1",
      title = "Yeni Duyuru",
      message = "Yarın gezi var",
      timestamp = millisAt(19, 23, 30),
      type = com.example.data.model.NotificationType.ANNOUNCEMENT,
      targetSubPageName = "ANNOUNCEMENTS"
    )
    val securityNotif = com.example.data.model.BirizNotification(
      id = "parent_sec_link_123",
      title = "Güvenlik Uyarısı",
      message = "Yeni veli hesabı bağlandı",
      timestamp = millisAt(19, 23, 30),
      type = com.example.data.model.NotificationType.PARENT_REGISTRATION,
      targetSubPageName = "HOME"
    )
    val updateNotif = com.example.data.model.BirizNotification(
      id = "app_update_1",
      title = "Yeni Sürüm",
      message = "Güncelleme hazır",
      timestamp = millisAt(19, 23, 30),
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "HOME"
    )

    val night2330 = millisAt(19, 23, 30)
    val morning1005 = millisAt(20, 10, 5)

    // Parent has personal quiet hours OFF, teacher deferral ON (21:00 - 10:00)
    assertTrue(com.example.util.NotificationPreferencesHelper.shouldDeferForParent(personalOff, teacherDeferral, starNotif, night2330))
    assertTrue(com.example.util.NotificationPreferencesHelper.shouldDeferForParent(personalOff, teacherDeferral, announcementNotif, night2330))
    assertFalse(com.example.util.NotificationPreferencesHelper.shouldDeferForParent(personalOff, teacherDeferral, securityNotif, night2330))
    assertFalse(com.example.util.NotificationPreferencesHelper.shouldDeferForParent(personalOff, teacherDeferral, updateNotif, night2330))

    // After 10:00 morning delivery time, routine notifications are no longer deferred
    assertFalse(com.example.util.NotificationPreferencesHelper.shouldDeferForParent(personalOff, teacherDeferral, starNotif, morning1005))

    // Delivery timestamp when only teacher deferral is ON: next day 10:00:05
    val deliveryTeacherOnly = com.example.util.NotificationPreferencesHelper.nextEffectiveParentDeliveryMillis(
      personalQuiet = personalOff,
      teacherDeferral = teacherDeferral,
      nowMillis = night2330
    )
    val calTeacherOnly = java.util.Calendar.getInstance().apply { timeInMillis = deliveryTeacherOnly }
    assertEquals(20, calTeacherOnly.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(10, calTeacherOnly.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(0, calTeacherOnly.get(java.util.Calendar.MINUTE))

    // Personal 22:00-08:00 + Teacher 21:00-10:00 -> waits until 10:00
    val personalShort = com.example.util.QuietHoursConfig(enabled = true, startHour = 22, startMinute = 0, endHour = 8, endMinute = 0)
    val deliveryCombinedTeacherLater = com.example.util.NotificationPreferencesHelper.nextEffectiveParentDeliveryMillis(
      personalQuiet = personalShort,
      teacherDeferral = teacherDeferral,
      nowMillis = night2330
    )
    val calCombined1 = java.util.Calendar.getInstance().apply { timeInMillis = deliveryCombinedTeacherLater }
    assertEquals(20, calCombined1.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(10, calCombined1.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(0, calCombined1.get(java.util.Calendar.MINUTE))

    // Personal 22:00-11:00 + Teacher 21:00-10:00 -> respects longer personal window (11:00)
    val personalLong = com.example.util.QuietHoursConfig(enabled = true, startHour = 22, startMinute = 0, endHour = 11, endMinute = 0)
    val deliveryCombinedPersonalLater = com.example.util.NotificationPreferencesHelper.nextEffectiveParentDeliveryMillis(
      personalQuiet = personalLong,
      teacherDeferral = teacherDeferral,
      nowMillis = night2330
    )
    val calCombined2 = java.util.Calendar.getInstance().apply { timeInMillis = deliveryCombinedPersonalLater }
    assertEquals(20, calCombined2.get(java.util.Calendar.DAY_OF_MONTH))
    assertEquals(11, calCombined2.get(java.util.Calendar.HOUR_OF_DAY))
    assertEquals(0, calCombined2.get(java.util.Calendar.MINUTE))

    // 30-minute time stepping wraps cleanly across midnight
    assertEquals(0 to 0, com.example.util.NotificationPreferencesHelper.stepTimeByMinutes(23, 30, 30))
    assertEquals(23 to 30, com.example.util.NotificationPreferencesHelper.stepTimeByMinutes(0, 0, -30))
    assertEquals("21:00 – 10:00", com.example.util.NotificationPreferencesHelper.formatDeferralRange(teacherDeferral))
  }

  @Test
  fun testCrossDeviceNotificationReadSyncStateAndSuppression() {
    val t1 = 1_700_000_000_000L
    val t2 = t1 + 60_000L
    val t3 = t2 + 60_000L

    val oldStarNotif = com.example.data.model.BirizNotification(
      id = "notif_star_old_1",
      title = "Yıldız",
      message = "+3 yıldız",
      timestamp = t1,
      type = com.example.data.model.NotificationType.STAR_REWARD,
      targetSubPageName = "STARS"
    )
    val oldOverdueNotif = com.example.data.model.BirizNotification(
      id = "notif_teacher_books_overdue_d100",
      title = "Geciken Kitaplar",
      message = "2 kitap gecikti",
      timestamp = t1 + 5_000L,
      type = com.example.data.model.NotificationType.LIBRARY,
      targetSubPageName = "KITAPLIK_LISTE"
    )
    val futureStarNotif = com.example.data.model.BirizNotification(
      id = "notif_star_new_2",
      title = "Yeni Yıldız",
      message = "+5 yıldız",
      timestamp = t3,
      type = com.example.data.model.NotificationType.STAR_REWARD,
      targetSubPageName = "STARS"
    )
    val updateV2 = com.example.data.model.BirizNotification(
      id = "app_update_200",
      title = "Yeni Sürüm v2.0.0",
      message = "Güncelleme hazır",
      timestamp = t1,
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "APP_UPDATE"
    )
    val updateV3 = com.example.data.model.BirizNotification(
      id = "app_update_300",
      title = "Yeni Sürüm v3.0.0",
      message = "Güncelleme hazır",
      timestamp = t1,
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "APP_UPDATE"
    )

    val oldChatMsg = com.example.data.model.ChatMessage(
      id = "msg_old_1",
      classId = "c1",
      studentId = "s1",
      studentNumber = "1",
      studentName = "Ali",
      parentName = "Ayşe",
      parentEmail = "ayse@test.com",
      isFromTeacher = false,
      senderName = "Ayşe",
      text = "Merhaba",
      timestamp = t1,
      status = com.example.data.model.MessageStatus.DELIVERED
    )
    val newChatMsg = oldChatMsg.copy(id = "msg_new_2", timestamp = t3, text = "Yeni mesaj")

    // Device A marks a single notification read
    val deviceASingle = com.example.util.NotificationLifecycleHelper.recordSingleNotificationRead(
      state = com.example.util.NotificationReadSyncState(),
      notificationId = oldStarNotif.id,
      extraDismissedMessageIds = listOf(oldChatMsg.id)
    )
    assertTrue(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(oldStarNotif, deviceASingle))
    assertFalse(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(oldOverdueNotif, deviceASingle))
    assertTrue(com.example.util.NotificationLifecycleHelper.isChatMessageNotificationDismissed(oldChatMsg, deviceASingle))
    assertFalse(com.example.util.NotificationLifecycleHelper.isChatMessageNotificationDismissed(newChatMsg, deviceASingle))

    // Device A clicks "Tümünü Okundu İşaretle" at t2
    val deviceAAllRead = com.example.util.NotificationLifecycleHelper.recordAllNotificationsRead(
      state = deviceASingle,
      currentNotifications = listOf(oldStarNotif, oldOverdueNotif, updateV2),
      currentUnreadMessageIds = listOf(oldChatMsg.id),
      currentSeenEventKeys = setOf("parent_reg_s1_veli@test.com"),
      nowMillis = t2
    )

    // Device B (brand-new device with empty local state) merges cloud state
    val deviceBMerged = com.example.util.NotificationLifecycleHelper.mergeReadSyncState(
      local = com.example.util.NotificationReadSyncState(),
      remote = deviceAAllRead
    )
    assertEquals(t2, com.example.util.NotificationLifecycleHelper.effectiveBaselineMs(deviceBMerged))
    assertTrue(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(oldStarNotif, deviceBMerged))
    assertTrue(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(oldOverdueNotif, deviceBMerged))
    assertTrue(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(updateV2, deviceBMerged))
    // Newer app update version (different ID) and future notifications after t2 MUST NOT be suppressed
    assertFalse(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(updateV3, deviceBMerged))
    assertFalse(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(futureStarNotif, deviceBMerged))
    assertTrue(com.example.util.NotificationLifecycleHelper.isChatMessageNotificationDismissed(oldChatMsg, deviceBMerged))
    assertFalse(com.example.util.NotificationLifecycleHelper.isChatMessageNotificationDismissed(newChatMsg, deviceBMerged))

    val pruned = com.example.util.NotificationLifecycleHelper.pruneDismissedNotifications(
      listOf(oldStarNotif, oldOverdueNotif, futureStarNotif, updateV2, updateV3),
      deviceBMerged
    )
    assertEquals(listOf(futureStarNotif.id, updateV3.id), pruned.map { it.id })

    // Zero-timestamp historical star record must NOT bypass baselineTimestampMs on a new device
    val zeroTsStar = com.example.data.model.StarRewardRecord(
      id = "star_zero",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "mat",
      categoryName = "Matematik",
      starCount = 2,
      note = "",
      timestamp = 0L
    )
    val evalRes = com.example.util.ActivityNotificationHelper.evaluateParentNotifications(
      previous = null,
      current = com.example.util.ActivityNotificationHelper.ActivitySnapshot(
        starRecords = listOf(zeroTsStar),
        hasStars = true
      ),
      linkedStudentIds = setOf("s1"),
      seenEventKeys = emptySet(),
      baselineTimestampMs = t2,
      nowMs = t2
    )
    assertTrue(evalRes.newNotifications.isEmpty())
    assertTrue("star_star_zero" in evalRes.updatedSeenKeys)
  }

  @Test
  fun testLibraryStudentPdfCurrentlyReadingExtraction() {
    val dayMs = 24L * 60L * 60L * 1000L
    val nowMs = 1_800_000_000_000L

    val books = listOf(
      // Multi-copy modern assignment: both student s1 (16 days -> overdue) and student s2
      com.example.data.model.Book(
        id = "b_overdue",
        registrationNo = 12,
        name = "Küçük Prens",
        author = "Antoine de Saint-Exupery",
        pageCount = 112,
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment("s1", "Semih Ahmet", nowMs - 16 * dayMs),
          com.example.data.model.ActiveAssignment("s2", "Zeynep", nowMs - 2 * dayMs)
        )
      ),
      // Modern assignment: student s1 borrowed 4 days ago (not overdue)
      com.example.data.model.Book(
        id = "b_recent",
        registrationNo = 5,
        name = "Şeker Portakalı",
        author = "Vasconcelos",
        pageCount = 184,
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment("s1", "Semih Ahmet", nowMs - 4 * dayMs)
        )
      ),
      // Legacy fallback assignment (empty activeAssignments, uses currentStudentId)
      com.example.data.model.Book(
        id = "b_legacy",
        registrationNo = 8,
        name = "Bursalı Ertuğrul",
        pageCount = 62,
        status = "Okunuyor",
        activeAssignments = emptyList(),
        currentStudentId = "s1",
        assignmentDate = nowMs - 3 * 60L * 60L * 1000L // Today (0 full days elapsed)
      ),
      // Book assigned only to another student (must NOT appear for s1)
      com.example.data.model.Book(
        id = "b_other",
        registrationNo = 19,
        name = "Pal Sokağı Çocukları",
        pageCount = 210,
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment("s2", "Zeynep", nowMs - 5 * dayMs)
        )
      ),
      // Shelf book (no active assignments)
      com.example.data.model.Book(
        id = "b_shelf",
        registrationNo = 20,
        name = "Beyaz Diş",
        pageCount = 160,
        status = "Rafta"
      )
    )

    val s1Active = com.example.util.LibraryPdfReportsHelper.extractCurrentlyReadingBooksForStudent(
      studentId = "s1",
      books = books,
      nowMs = nowMs
    )
    assertEquals(3, s1Active.size)
    // Sorted oldest assignment first
    assertEquals("b_overdue", s1Active[0].bookId)
    assertEquals(16, s1Active[0].elapsedDays)
    assertTrue(s1Active[0].isOverdue)

    assertEquals("b_recent", s1Active[1].bookId)
    assertEquals(4, s1Active[1].elapsedDays)
    assertFalse(s1Active[1].isOverdue)

    assertEquals("b_legacy", s1Active[2].bookId)
    assertEquals(0, s1Active[2].elapsedDays)
    assertFalse(s1Active[2].isOverdue)

    // Student with no active books returns empty list cleanly
    val s3Active = com.example.util.LibraryPdfReportsHelper.extractCurrentlyReadingBooksForStudent(
      studentId = "s3",
      books = books,
      nowMs = nowMs
    )
    assertTrue(s3Active.isEmpty())
  }

  @Test
  fun testLibraryRequestValidationAndRegisteredBookPageLock() {
    val helper = com.example.util.LibraryRequestPersistenceHelper
    val dayMs = 24L * 60L * 60L * 1000L
    val startMs = 1_760_000_000_000L
    val registeredBook = com.example.data.model.Book(
      id = "book_kp",
      registrationNo = 14,
      name = "Küçük Prens",
      author = "Antoine de Saint-Exupéry",
      pageCount = 112,
      status = "Rafta",
      activeAssignments = listOf(
        com.example.data.model.ActiveAssignment("s2", "Zeynep", startMs)
      )
    )
    val bookReadByS1 = com.example.data.model.Book(
      id = "book_istanbul",
      registrationNo = 22,
      name = "İstanbul Masalları",
      author = "Ahmet Yazar",
      pageCount = 85,
      status = "Okunuyor",
      activeAssignments = listOf(
        com.example.data.model.ActiveAssignment("s1", "Semih Ahmet", startMs)
      )
    )
    val classBooks = listOf(registeredBook, bookReadByS1)

    // 1. Türkçe büyük/küçük harf duyarsız eşleşme ("istanbul masalları" -> "İstanbul Masalları")
    assertEquals("book_istanbul", helper.findMatchingLibraryBook(classBooks, "  istanbul masalları ")?.id)
    assertEquals("book_kp", helper.findMatchingLibraryBook(classBooks, "KÜÇÜK PRENS")?.id)
    assertNull(helper.findMatchingLibraryBook(classBooks, "Bilinmeyen Kitap"))

    // 2. Kayıtlı kitap seçildiğinde veli farklı sayfa sayısı gönderse bile kütüphanedeki kilitli sayfa sayısı kullanılır
    val lockedRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "küçük prens",
      rawAuthor = "Farklı Yazar",
      enteredPageCount = 999,
      startDateMs = startMs,
      classBooks = classBooks,
      existingRequests = emptyList(),
      nowMs = startMs
    )
    assertTrue(lockedRes.isValid)
    assertEquals("book_kp", lockedRes.matchedExistingBook?.id)
    assertEquals(112, lockedRes.resolvedPageCount)
    assertEquals("Antoine de Saint-Exupéry", lockedRes.resolvedAuthor)

    // 3. Öğrencinin zaten aktif olarak okuduğu kitap için yeni başlama talebi engellenmeli
    val alreadyReadingRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "İstanbul Masalları",
      rawAuthor = "",
      enteredPageCount = 85,
      startDateMs = startMs,
      classBooks = classBooks,
      existingRequests = emptyList(),
      nowMs = startMs
    )
    assertFalse(alreadyReadingRes.isValid)
    assertTrue(alreadyReadingRes.errorMessage!!.contains("zaten okumaktadır"))

    // 4. Aynı kitap için zaten bekleyen bir başlama talebi varsa mükerrer talep engellenmeli
    val existingPendingStart = com.example.data.model.LibraryBookRequest(
      id = "req_pending_1",
      classId = "c1",
      studentId = "s1",
      studentName = "Semih Ahmet",
      requestType = com.example.data.model.LibraryRequestType.START_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      bookName = "Şeker Portakalı",
      pageCount = 184,
      startDate = startMs
    )
    val dupStartRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "şeker portakalı",
      rawAuthor = "",
      enteredPageCount = 184,
      startDateMs = startMs,
      classBooks = classBooks,
      existingRequests = listOf(existingPendingStart),
      nowMs = startMs
    )
    assertFalse(dupStartRes.isValid)
    assertTrue(dupStartRes.errorMessage!!.contains("bekleyen"))

    // 5. Yeni kitap geçerli verilerle onaylanmaya hazır olmalı
    val brandNewRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "momo",
      rawAuthor = "michael ende",
      enteredPageCount = 240,
      startDateMs = startMs,
      classBooks = classBooks,
      existingRequests = emptyList(),
      nowMs = startMs
    )
    assertTrue(brandNewRes.isValid)
    assertNull(brandNewRes.matchedExistingBook)
    assertEquals(240, brandNewRes.resolvedPageCount)

    // 5b. Başlama tarihi yalnızca [bugün - 1 ay, bugün] aralığında olabilir
    val oneMonthAgoMs = helper.subtractOneCalendarMonthStart(startMs)
    val startFutureRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "momo",
      rawAuthor = "michael ende",
      enteredPageCount = 240,
      startDateMs = startMs + dayMs,
      classBooks = classBooks,
      existingRequests = emptyList(),
      nowMs = startMs
    )
    assertFalse(startFutureRes.isValid)
    assertTrue(startFutureRes.errorMessage!!.contains("ileri"))

    val startTooOldRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "momo",
      rawAuthor = "michael ende",
      enteredPageCount = 240,
      startDateMs = oneMonthAgoMs - dayMs,
      classBooks = classBooks,
      existingRequests = emptyList(),
      nowMs = startMs
    )
    assertFalse(startTooOldRes.isValid)
    assertTrue(startTooOldRes.errorMessage!!.contains("1 ay"))

    val startExactOneMonthRes = helper.validateStartBookRequest(
      studentId = "s1",
      rawBookName = "momo",
      rawAuthor = "michael ende",
      enteredPageCount = 240,
      startDateMs = oneMonthAgoMs,
      classBooks = classBooks,
      existingRequests = emptyList(),
      nowMs = startMs
    )
    assertTrue(startExactOneMonthRes.isValid)

    // 6. Kitap Bitti doğrulaması: bitiş tarihi yalnızca [başlama günü, bugün] aralığında olabilir
    val fixedNowMs = startMs + 3 * dayMs
    val invalidFinishBeforeStart = helper.validateFinishBookRequest(
      studentId = "s1",
      book = bookReadByS1,
      startDateMs = startMs,
      endDateMs = startMs - 2 * dayMs,
      existingRequests = emptyList(),
      nowMs = fixedNowMs
    )
    assertFalse(invalidFinishBeforeStart.isValid)
    assertTrue(invalidFinishBeforeStart.errorMessage!!.contains("önce olamaz"))

    // İleri tarih (yarın ve sonrası) engellenmeli
    val invalidFinishFuture = helper.validateFinishBookRequest(
      studentId = "s1",
      book = bookReadByS1,
      startDateMs = startMs,
      endDateMs = fixedNowMs + dayMs,
      existingRequests = emptyList(),
      nowMs = fixedNowMs
    )
    assertFalse(invalidFinishFuture.isValid)
    assertTrue(invalidFinishFuture.errorMessage!!.contains("ileri"))

    // Başlama günü, ara gün ve bugün geçerli olmalı
    val validFinishSameDay = helper.validateFinishBookRequest(
      studentId = "s1",
      book = bookReadByS1,
      startDateMs = startMs,
      endDateMs = startMs,
      existingRequests = emptyList(),
      nowMs = fixedNowMs
    )
    assertTrue(validFinishSameDay.isValid)

    val validFinishToday = helper.validateFinishBookRequest(
      studentId = "s1",
      book = bookReadByS1,
      startDateMs = startMs,
      endDateMs = fixedNowMs,
      existingRequests = emptyList(),
      nowMs = fixedNowMs
    )
    assertTrue(validFinishToday.isValid)

    val validFinishMiddleDay = helper.validateFinishBookRequest(
      studentId = "s1",
      book = bookReadByS1,
      startDateMs = startMs,
      endDateMs = startMs + dayMs,
      existingRequests = emptyList(),
      nowMs = fixedNowMs
    )
    assertTrue(validFinishMiddleDay.isValid)

    // Aynı kitap için bekleyen bitirme talebi varsa mükerrer talep engellenmeli
    val pendingFinishReq = com.example.data.model.LibraryBookRequest(
      id = "req_fin_1",
      classId = "c1",
      studentId = "s1",
      studentName = "Semih Ahmet",
      requestType = com.example.data.model.LibraryRequestType.FINISH_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      existingBookId = bookReadByS1.id,
      bookName = bookReadByS1.name,
      pageCount = bookReadByS1.pageCount,
      startDate = startMs,
      endDate = startMs + dayMs
    )
    val dupFinishRes = helper.validateFinishBookRequest(
      studentId = "s1",
      book = bookReadByS1,
      startDateMs = startMs,
      endDateMs = startMs + dayMs,
      existingRequests = listOf(pendingFinishReq)
    )
    assertFalse(dupFinishRes.isValid)
    assertTrue(dupFinishRes.errorMessage!!.contains("bekleyen"))
  }

  @Test
  fun testLibraryRequestTwoWayNotifications() {
    val notifHelper = com.example.util.ActivityNotificationHelper
    val baseline = 10_000L
    val now = 25_000L
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "45", fullName = "Semih Ahmet", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "12", fullName = "Zeynep", gender = "Kız")
    )

    // 1. Öğretmen bildirimleri: yeni bekleyen START_BOOK ve FINISH_BOOK talepleri KITAPLIK_ISTEKLER hedefiyle üretilir
    val oldPendingReq = com.example.data.model.LibraryBookRequest(
      id = "req_old",
      classId = "c1",
      studentId = "s1",
      studentName = "Semih Ahmet",
      requestType = com.example.data.model.LibraryRequestType.START_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      bookName = "Eski Kitap",
      pageCount = 50,
      createdAt = 5_000L // baseline öncesi -> yeni cihazda bildirim üretmemeli
    )
    val newStartReq = com.example.data.model.LibraryBookRequest(
      id = "req_start_new",
      classId = "c1",
      studentId = "s1",
      studentName = "Semih Ahmet",
      requestType = com.example.data.model.LibraryRequestType.START_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      bookName = "Küçük Prens",
      pageCount = 112,
      createdAt = 15_000L
    )
    val newFinishReq = com.example.data.model.LibraryBookRequest(
      id = "req_finish_new",
      classId = "c1",
      studentId = "s1",
      studentName = "Semih Ahmet",
      requestType = com.example.data.model.LibraryRequestType.FINISH_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      existingBookId = "b1",
      bookName = "Momo",
      pageCount = 240,
      startDate = 11_000L,
      endDate = 18_000L,
      createdAt = 18_000L
    )

    val teacherRes = notifHelper.evaluateTeacherOperationalNotifications(
      previousAnnouncements = null,
      currentAnnouncements = emptyList(),
      books = emptyList(),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now,
      previousLibraryRequests = null,
      currentLibraryRequests = listOf(oldPendingReq, newStartReq, newFinishReq)
    )
    assertEquals(2, teacherRes.newNotifications.size)
    assertTrue(teacherRes.newNotifications.all { it.targetSubPageName == "KITAPLIK_ISTEKLER" })
    assertTrue(teacherRes.newNotifications.any { it.title.contains("Veli Kitap İsteği") && it.message.contains("Küçük Prens") })
    assertTrue(teacherRes.newNotifications.any { it.title.contains("Kitap Bitti Talebi") && it.message.contains("Momo") })

    // Tekrar değerlendirildiğinde mükerrer öğretmen bildirimi üretmemeli
    val teacherRepeat = notifHelper.evaluateTeacherOperationalNotifications(
      previousAnnouncements = null,
      currentAnnouncements = emptyList(),
      books = emptyList(),
      seenEventKeys = teacherRes.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 1_000L,
      previousLibraryRequests = listOf(oldPendingReq, newStartReq, newFinishReq),
      currentLibraryRequests = listOf(oldPendingReq, newStartReq, newFinishReq)
    )
    assertTrue(teacherRepeat.newNotifications.isEmpty())

    // 2. Veli bildirimleri: onay (yıldızlı) ve ret (gerekçeli) bildirimleri READING hedefiyle yalnızca kendi öğrencisine gider
    val approvedFinish = newFinishReq.copy(
      status = com.example.data.model.LibraryRequestStatus.APPROVED,
      earnedStarsPreview = 24,
      reviewedAt = 21_000L
    )
    val rejectedStart = newStartReq.copy(
      status = com.example.data.model.LibraryRequestStatus.REJECTED,
      rejectionReason = "Sayfa sayısı hatalı girilmiş",
      reviewedAt = 22_000L
    )
    val otherStudentApproved = approvedFinish.copy(
      id = "req_other_student",
      studentId = "s2",
      studentName = "Zeynep"
    )

    val parentPrev = com.example.util.ActivityNotificationHelper.ActivitySnapshot(
      libraryRequests = listOf(newStartReq, newFinishReq),
      students = students,
      hasLibraryRequests = true
    )
    val parentCurr = parentPrev.copy(
      libraryRequests = listOf(approvedFinish, rejectedStart, otherStudentApproved)
    )
    val parentRes = notifHelper.evaluateParentNotifications(
      previous = parentPrev,
      current = parentCurr,
      linkedStudentIds = setOf("s1"),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now
    )
    assertEquals(2, parentRes.newNotifications.size)
    assertTrue(parentRes.newNotifications.all { it.targetSubPageName == "READING" && it.targetId == "s1" })
    assertTrue(parentRes.newNotifications.any { it.title.contains("Onaylandı") && it.message.contains("+24 ⭐") })
    assertTrue(parentRes.newNotifications.any { it.title.contains("Reddedildi") && it.message.contains("Sayfa sayısı hatalı girilmiş") })
    assertFalse(parentRes.newNotifications.any { it.message.contains("Zeynep") })
  }

  @Test
  fun testParentChatAndReactionStrictPrivacyIsolation() {
    val msgArasMine = com.example.data.model.ChatMessage(
      id = "msg_aras_1",
      classId = "c1",
      studentId = "s_aras",
      studentName = "ARAS GÖKKAYA",
      studentNumber = "10",
      parentName = "Aras Annesi",
      parentEmail = "aras.anne@example.com",
      isFromTeacher = false,
      senderName = "Aras Annesi",
      text = "Merhaba hocam",
      timestamp = 50_000L,
      reactions = mapOf("teacher" to "👍")
    )
    val msgArasOtherParent = msgArasMine.copy(
      id = "msg_aras_2",
      parentName = "Aras Babası",
      parentEmail = "aras.baba@example.com",
      text = "Baba özel mesajı"
    )
    val msgAhmet = msgArasMine.copy(
      id = "msg_ahmet_1",
      studentId = "s_ahmet",
      studentName = "AHMET ASAF IŞIK",
      parentName = "Ahmet Velisi",
      parentEmail = "ahmet.veli@example.com",
      text = "Teşekkür ederim"
    )
    val msgAyse = msgArasMine.copy(
      id = "msg_ayse_1",
      studentId = "s_ayse",
      studentName = "AYŞE MİRAY BORHAN",
      parentName = "Ayşe Velisi",
      parentEmail = "ayse.veli@example.com",
      text = "iyi akşamlar hocam"
    )
    val msgTeacherToAhmet = msgAhmet.copy(
      id = "msg_ahmet_t",
      isFromTeacher = true,
      senderName = "Cihan Özel"
    )
    val msgTeacherToArasMine = msgArasMine.copy(
      id = "msg_aras_t",
      isFromTeacher = true,
      senderName = "Cihan Özel"
    )

    val allMessages = listOf(msgArasMine, msgArasOtherParent, msgAhmet, msgAyse, msgTeacherToAhmet, msgTeacherToArasMine)

    // 1. Sadece ARAS GÖKKAYA'ya bağlı anne (aras.anne@example.com) yalnızca kendi özel sohbetini görür
    val visibleForArasMom = com.example.util.ChatVisibilityHelper.filterVisibleMessages(
      messages = allMessages,
      viewerIsTeacher = false,
      viewerIsParent = true,
      currentParentEmail = "aras.anne@example.com",
      clearTimestamps = emptyMap(),
      linkedParentStudentIds = listOf("s_aras")
    )
    assertEquals(listOf("msg_aras_1", "msg_aras_t"), visibleForArasMom.map { it.id })

    // 2. Fail-closed: linkedParentStudentIds boşken (ör. giriş geçiş anı) HİÇBİR mesaj ve tepki görünmez
    val visibleWhenUnlinked = com.example.util.ChatVisibilityHelper.filterVisibleMessages(
      messages = allMessages,
      viewerIsTeacher = false,
      viewerIsParent = true,
      currentParentEmail = "aras.anne@example.com",
      clearTimestamps = emptyMap(),
      linkedParentStudentIds = emptyList()
    )
    assertTrue(visibleWhenUnlinked.isEmpty())
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = msgTeacherToAhmet,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = emptyList(),
        currentUserEmail = "aras.anne@example.com"
      )
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
        msg = msgAhmet,
        reactorParticipantKey = "teacher",
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = emptyList(),
        currentUserEmail = "aras.anne@example.com"
      )
    )

    // 3. Tepki bildirimi: ARAS velisi AHMET veya AYŞE mesajlarına verilen öğretmen tepkisini ASLA almaz
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
        msg = msgAhmet,
        reactorParticipantKey = "teacher",
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s_aras"),
        currentUserEmail = "aras.anne@example.com"
      )
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
        msg = msgAyse,
        reactorParticipantKey = "teacher",
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s_aras"),
        currentUserEmail = "aras.anne@example.com"
      )
    )

    // 4. Çoklu veli gizliliği: ARAS'ın annesi, ARAS'ın babasının özel mesajına gelen tepkiyi ASLA almaz
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
        msg = msgArasOtherParent,
        reactorParticipantKey = "teacher",
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s_aras"),
        currentUserEmail = "aras.anne@example.com"
      )
    )

    // 5. Kendi öğrencisinin kendi sohbetine öğretmenin bıraktığı tepki izinli, kendi bıraktığı tepki engelli
    assertTrue(
      com.example.util.NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
        msg = msgArasMine,
        reactorParticipantKey = "teacher",
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s_aras"),
        currentUserEmail = "aras.anne@example.com"
      )
    )
    val ownKey = com.example.util.ChatFeatureHelper.reactionParticipantKey(
      viewerIsTeacher = false,
      userEmail = "aras.anne@example.com",
      studentId = "s_aras"
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
        msg = msgArasMine,
        reactorParticipantKey = ownKey,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s_aras"),
        currentUserEmail = "aras.anne@example.com"
      )
    )

    // 6. İlk girişte veya boş ilk önbellek sonrası geçmiş tepkiler bildirim patlatmaz; yalnızca canlı değişimler üretir
    val loginBaseline = 100_000L
    assertFalse(
      com.example.util.NotificationLifecycleHelper.shouldEmitLiveReactionNotification(
        msgId = msgArasMine.id,
        msgTimestamp = 50_000L,
        reactorParticipantKey = "teacher",
        newEmoji = "👍",
        prevReactionsSnapshot = null,
        effectiveBaselineMs = loginBaseline
      )
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.shouldEmitLiveReactionNotification(
        msgId = msgArasMine.id,
        msgTimestamp = 50_000L,
        reactorParticipantKey = "teacher",
        newEmoji = "👍",
        prevReactionsSnapshot = emptyMap(),
        effectiveBaselineMs = loginBaseline
      )
    )
    assertTrue(
      com.example.util.NotificationLifecycleHelper.shouldEmitLiveReactionNotification(
        msgId = msgArasMine.id,
        msgTimestamp = 50_000L,
        reactorParticipantKey = "teacher",
        newEmoji = "👍",
        prevReactionsSnapshot = mapOf(msgArasMine.id to emptyMap()),
        effectiveBaselineMs = loginBaseline
      )
    )
    assertFalse(
      com.example.util.NotificationLifecycleHelper.shouldEmitLiveReactionNotification(
        msgId = msgArasMine.id,
        msgTimestamp = 50_000L,
        reactorParticipantKey = "teacher",
        newEmoji = "👍",
        prevReactionsSnapshot = mapOf(msgArasMine.id to mapOf("teacher" to "👍")),
        effectiveBaselineMs = loginBaseline
      )
    )
  }

  @Test
  fun testSanitizeCachedNotificationsPurgesLeakedCrossStudentAndTeacherAlerts() {
    val arasBookReminder = com.example.data.model.BirizNotification(
      id = "notif_book_overdue_b1_s_aras_w0",
      title = "⏰ Kitap İade Hatırlatması",
      message = "ARAS GÖKKAYA, Malatyalı İlyas kitabını ödünç alalı 14 gün oldu.",
      timestamp = 10_000L,
      type = com.example.data.model.NotificationType.LIBRARY,
      targetSubPageName = "READING",
      targetId = "s_aras"
    )
    val leakedAhmetReact = com.example.data.model.BirizNotification(
      id = "msg_react_msg_ahmet_1_teacher_123",
      title = "👍 Mesajınıza Tepki Bıraktı",
      message = "Cihan Özel (AHMET ASAF IŞIK): \"Teşekkür ederim\" mesajına 👍 tepkisi verdi.",
      timestamp = 10_000L,
      type = com.example.data.model.NotificationType.MESSAGE,
      targetSubPageName = "COMMUNICATION",
      targetId = "s_ahmet"
    )
    val leakedAyseReact = leakedAhmetReact.copy(
      id = "msg_react_msg_ayse_1_teacher_456",
      message = "Cihan Özel (AYŞE MİRAY BORHAN): \"iyi akşamlar hocam\" mesajına 👍 tepkisi verdi.",
      targetId = "s_ayse"
    )
    val leakedOtherParentSameStudentReact = com.example.data.model.BirizNotification(
      id = "msg_react_msg_aras_baba_teacher_789",
      title = "👍 Mesajınıza Tepki Bıraktı",
      message = "Cihan Özel (ARAS GÖKKAYA): \"Baba mesajı\" mesajına 👍 tepkisi verdi.",
      timestamp = 10_000L,
      type = com.example.data.model.NotificationType.MESSAGE,
      targetSubPageName = "COMMUNICATION",
      targetId = "s_aras"
    )
    val teacherOnlyNotif = com.example.data.model.BirizNotification(
      id = "msg_notif_s_aras",
      title = "Yeni Veli Mesajı 💬",
      message = "Öğretmen görünümü mesaj bildirimi",
      timestamp = 10_000L,
      type = com.example.data.model.NotificationType.MESSAGE,
      targetSubPageName = "ILETISIM_MESAJLAR",
      targetId = "s_aras"
    )
    val validArasReact = com.example.data.model.BirizNotification(
      id = "msg_react_msg_aras_anne_teacher_999",
      title = "👍 Mesajınıza Tepki Bıraktı",
      message = "Cihan Özel (ARAS GÖKKAYA): \"Teşekkürler\" mesajına 👍 tepkisi verdi.",
      timestamp = 10_000L,
      type = com.example.data.model.NotificationType.MESSAGE,
      targetSubPageName = "COMMUNICATION",
      targetId = "s_aras"
    )
    val appUpdateNotif = com.example.data.model.BirizNotification(
      id = "app_update_2000",
      title = "Yeni Sürüm",
      message = "v2.0.0 hazır",
      timestamp = 10_000L,
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "APP_UPDATE",
      targetId = "2000"
    )

    val msgsById = mapOf(
      "msg_aras_baba" to com.example.data.model.ChatMessage(
        id = "msg_aras_baba",
        classId = "c1",
        studentId = "s_aras",
        studentName = "ARAS GÖKKAYA",
        studentNumber = "10",
        parentName = "Aras Babası",
        parentEmail = "aras.baba@example.com",
        isFromTeacher = false,
        senderName = "Aras Babası",
        text = "Baba mesajı",
        timestamp = 9_000L
      ),
      "msg_aras_anne" to com.example.data.model.ChatMessage(
        id = "msg_aras_anne",
        classId = "c1",
        studentId = "s_aras",
        studentName = "ARAS GÖKKAYA",
        studentNumber = "10",
        parentName = "Aras Annesi",
        parentEmail = "aras.anne@example.com",
        isFromTeacher = false,
        senderName = "Aras Annesi",
        text = "Teşekkürler",
        timestamp = 9_500L
      )
    )

    val sanitized = com.example.util.NotificationLifecycleHelper.sanitizeNotificationsForViewer(
      notifications = listOf(
        arasBookReminder,
        leakedAhmetReact,
        leakedAyseReact,
        leakedOtherParentSameStudentReact,
        teacherOnlyNotif,
        validArasReact,
        appUpdateNotif
      ),
      viewerIsTeacher = false,
      viewerIsParent = true,
      linkedParentStudentIds = listOf("s_aras"),
      currentUserEmail = "aras.anne@example.com",
      messagesById = msgsById
    )

    assertEquals(
      listOf(arasBookReminder.id, validArasReact.id, appUpdateNotif.id),
      sanitized.map { it.id }
    )
  }

  @Test
  fun testAuthSessionRoutingNeverShowsRoleSelectionForExistingUsers() {
    val helper = com.example.util.AuthSessionRoutingHelper

    // 1. Açılışta oturumu açık ve yerel kaydı eşleşen ÖĞRETMEN doğrudan öğretmen paneline açılır (ROLE_AND_KVKK asla gösterilmez)
    val teacherLaunch = helper.resolveInitialLaunchDecision(
      hasFirebaseUser = true,
      currentUid = "uid_teacher_1",
      currentEmail = "ogretmen@okul.edu.tr",
      savedUid = "uid_teacher_1",
      savedEmail = "ogretmen@okul.edu.tr",
      savedRoleCode = "OGRETMEN",
      hasSavedClassroom = true
    )
    assertEquals(com.example.ui.viewmodel.ScreenState.TEACHER_DASHBOARD, teacherLaunch.screen)
    assertEquals(com.example.data.model.UserRole.TEACHER, teacherLaunch.role)
    assertFalse(teacherLaunch.isAuthResolving)
    assertTrue(teacherLaunch.matchedSavedSession)

    // 2. Açılışta oturumu açık ve yerel kaydı eşleşen VELİ doğrudan veli portalına açılır
    val parentLaunch = helper.resolveInitialLaunchDecision(
      hasFirebaseUser = true,
      currentUid = "uid_parent_1",
      currentEmail = "veli@example.com",
      savedUid = "uid_parent_1",
      savedEmail = "veli@example.com",
      savedRoleCode = "VELI",
      hasSavedClassroom = true
    )
    assertEquals(com.example.ui.viewmodel.ScreenState.PARENT_PORTAL, parentLaunch.screen)
    assertEquals(com.example.data.model.UserRole.PARENT, parentLaunch.role)
    assertFalse(parentLaunch.isAuthResolving)
    assertTrue(parentLaunch.matchedSavedSession)

    // 3. Oturum açık ancak yerel önbellek boş veya farklı kullanıcıya aitse ROLE_AND_KVKK yerine GOOGLE_SIGN_IN + isAuthResolving=true açılır
    val coldSignInLaunch = helper.resolveInitialLaunchDecision(
      hasFirebaseUser = true,
      currentUid = "uid_teacher_new_device",
      currentEmail = "ogretmen@okul.edu.tr",
      savedUid = "uid_other_user",
      savedEmail = "baska@example.com",
      savedRoleCode = "VELI",
      hasSavedClassroom = true
    )
    assertEquals(com.example.ui.viewmodel.ScreenState.GOOGLE_SIGN_IN, coldSignInLaunch.screen)
    assertTrue(coldSignInLaunch.isAuthResolving)
    assertFalse(coldSignInLaunch.matchedSavedSession)

    // 4. Profil dokümanı eski/UYE veya küçük harfli kalsa bile bulutta öğretmene ait sınıf varsa TEACHER_DASHBOARD döner
    val recoveredTeacherRoute = helper.resolveAuthenticatedRoute(
      isFreshRegistration = false,
      profileLoadedFromCloud = true,
      profileRole = "uye",
      hasResolvedTeacherClass = true,
      hasCloudLinkedParentStudents = false,
      hasMatchingLocalTeacherClass = false,
      hasMatchingLocalParentSession = false
    )
    assertEquals(
      com.example.util.AuthSessionRoutingHelper.AuthenticatedRouteTarget.TEACHER_DASHBOARD,
      recoveredTeacherRoute
    )

    // 5. Profil dokümanı UYE kalsa bile bulutta bağlı öğrenci varsa PARENT_PORTAL döner
    val recoveredParentRoute = helper.resolveAuthenticatedRoute(
      isFreshRegistration = false,
      profileLoadedFromCloud = true,
      profileRole = "UYE",
      hasResolvedTeacherClass = false,
      hasCloudLinkedParentStudents = true,
      hasMatchingLocalTeacherClass = false,
      hasMatchingLocalParentSession = false
    )
    assertEquals(
      com.example.util.AuthSessionRoutingHelper.AuthenticatedRouteTarget.PARENT_PORTAL,
      recoveredParentRoute
    )

    // 6. Bulut okuma zaman aşımına uğrarsa (profileLoadedFromCloud=false) yerel eşleşen oturum varsa panele devam eder
    val offlineTeacherFallback = helper.resolveAuthenticatedRoute(
      isFreshRegistration = false,
      profileLoadedFromCloud = false,
      profileRole = "UYE",
      hasResolvedTeacherClass = false,
      hasCloudLinkedParentStudents = false,
      hasMatchingLocalTeacherClass = true,
      hasMatchingLocalParentSession = false
    )
    assertEquals(
      com.example.util.AuthSessionRoutingHelper.AuthenticatedRouteTarget.TEACHER_DASHBOARD,
      offlineTeacherFallback
    )

    // 7. Bulut okuma zaman aşımına uğrar ve yerel kayıt da yoksa ASLA ROLE_AND_KVKK ekranına düşürmez, RETRY_NETWORK_ERROR döner
    val offlineNoLocalRoute = helper.resolveAuthenticatedRoute(
      isFreshRegistration = false,
      profileLoadedFromCloud = false,
      profileRole = "UYE",
      hasResolvedTeacherClass = false,
      hasCloudLinkedParentStudents = false,
      hasMatchingLocalTeacherClass = false,
      hasMatchingLocalParentSession = false
    )
    assertEquals(
      com.example.util.AuthSessionRoutingHelper.AuthenticatedRouteTarget.RETRY_NETWORK_ERROR,
      offlineNoLocalRoute
    )

    // 8. Gerçekten buluttan doğrulanmış rolsüz yeni kullanıcı veya yeni kayıt -> ROLE_AND_KVKK
    val genuinelyNewUserRoute = helper.resolveAuthenticatedRoute(
      isFreshRegistration = false,
      profileLoadedFromCloud = true,
      profileRole = "UYE",
      hasResolvedTeacherClass = false,
      hasCloudLinkedParentStudents = false,
      hasMatchingLocalTeacherClass = false,
      hasMatchingLocalParentSession = false
    )
    assertEquals(
      com.example.util.AuthSessionRoutingHelper.AuthenticatedRouteTarget.ROLE_AND_KVKK,
      genuinelyNewUserRoute
    )

    val freshRegistrationRoute = helper.resolveAuthenticatedRoute(
      isFreshRegistration = true,
      profileLoadedFromCloud = true,
      profileRole = "TEACHER",
      hasResolvedTeacherClass = true,
      hasCloudLinkedParentStudents = false,
      hasMatchingLocalTeacherClass = true,
      hasMatchingLocalParentSession = false
    )
    assertEquals(
      com.example.util.AuthSessionRoutingHelper.AuthenticatedRouteTarget.ROLE_AND_KVKK,
      freshRegistrationRoute
    )
  }

  @Test
  fun testBuildChannelPreviewTestAndReleaseBadges() {
    val manager = com.example.util.AppUpdateManager
    assertTrue(manager.isPreviewBuild(buildChannel = "preview", versionCode = 1001, buildRepo = ""))
    assertFalse(manager.isPreviewBuild(buildChannel = "test", versionCode = 1161, buildRepo = "CHNZL/biriz"))
    assertFalse(manager.isPreviewBuild(buildChannel = "release", versionCode = 1162, buildRepo = "CHNZL/biriz"))

    assertTrue(manager.isTestChannelBuild("test"))
    assertFalse(manager.isTestChannelBuild("release"))

    assertEquals(
      "Önizleme Sürümü",
      manager.formatLoginVersionBadge(
        versionName = "1.0.1",
        buildChannel = "preview",
        hasUpdateAvailable = true,
        versionCode = 1001,
        buildRepo = ""
      )
    )
    assertEquals(
      "v1.01.61 • Test",
      manager.formatLoginVersionBadge(
        versionName = "1.01.61",
        buildChannel = "test",
        hasUpdateAvailable = false,
        versionCode = 1161,
        buildRepo = "CHNZL/biriz"
      )
    )
    assertEquals(
      "v1.01.62 • Güncelleme Var!",
      manager.formatLoginVersionBadge(
        versionName = "1.01.62",
        buildChannel = "release",
        hasUpdateAvailable = true,
        versionCode = 1162,
        buildRepo = "CHNZL/biriz"
      )
    )
    assertEquals(
      "v1.01.62 • Güncelle",
      manager.formatLoginVersionBadge(
        versionName = "1.01.62",
        buildChannel = "release",
        hasUpdateAvailable = false,
        versionCode = 1162,
        buildRepo = "CHNZL/biriz"
      )
    )
  }

  @Test
  fun testTeacherMessageInboxSortingColorStatesAndPrimaryParentSelection() {
    val helper = com.example.util.TeacherMessageInboxHelper

    val parentA = com.example.data.model.LinkedParentAccount(email = "a@test.com", name = "Veli A", relationship = "Anne")
    val parentB = com.example.data.model.LinkedParentAccount(email = "b@test.com", name = "Veli B", relationship = "Baba")
    val parentC1 = com.example.data.model.LinkedParentAccount(email = "c1@test.com", name = "Veli C1", relationship = "Anne")
    val parentC2 = com.example.data.model.LinkedParentAccount(email = "c2@test.com", name = "Veli C2", relationship = "Baba")
    val parentD = com.example.data.model.LinkedParentAccount(email = "d@test.com", name = "Veli D", relationship = "Anne")

    val s1 = com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "ALİ CAN", gender = "Erkek", parentEmail = "a@test.com", parentName = "Veli A", linkedParents = listOf(parentA))
    val s2 = com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "BEREN SU", gender = "Kız", parentEmail = "b@test.com", parentName = "Veli B", linkedParents = listOf(parentB))
    val s3 = com.example.data.model.Student(id = "s3", studentNumber = "3", fullName = "CEM KAYA", gender = "Erkek", parentEmail = "c1@test.com", parentName = "Veli C1", linkedParents = listOf(parentC1, parentC2))
    val s4 = com.example.data.model.Student(id = "s4", studentNumber = "4", fullName = "DEFNE ARSLAN", gender = "Kız", parentEmail = "d@test.com", parentName = "Veli D", linkedParents = listOf(parentD))
    val s5Passive = com.example.data.model.Student(id = "s5", studentNumber = "5", fullName = "EFE YILMAZ", gender = "Erkek")

    val msgs = listOf(
      // s1: Okunmuş mesaj -> READ_CONVERSATION (Sarı)
      com.example.data.model.ChatMessage(
        id = "m1", classId = "c1", studentId = "s1", studentName = "ALİ CAN", studentNumber = "1",
        parentName = "Veli A", parentEmail = "a@test.com", isFromTeacher = false, senderName = "Veli A",
        text = "Teşekkürler hocam", timestamp = 5_000L, status = com.example.data.model.MessageStatus.READ
      ),
      // s2: Yeni okunmamış mesaj (t = 2_000L) -> HAS_UNREAD (Yeşil), 2. sırada olmalı
      com.example.data.model.ChatMessage(
        id = "m2", classId = "c1", studentId = "s2", studentName = "BEREN SU", studentNumber = "2",
        parentName = "Veli B", parentEmail = "b@test.com", isFromTeacher = false, senderName = "Veli B",
        text = "Hocam yarın sınav var mı?", timestamp = 2_000L, status = com.example.data.model.MessageStatus.DELIVERED
      ),
      // s3: En eski okunmamış mesaj c2'den (t = 1_000L) -> HAS_UNREAD (Yeşil), EN ÜSTTE olmalı!
      com.example.data.model.ChatMessage(
        id = "m3_old", classId = "c1", studentId = "s3", studentName = "CEM KAYA", studentNumber = "3",
        parentName = "Veli C2", parentEmail = "c2@test.com", isFromTeacher = false, senderName = "Veli C2",
        text = "İlk yazan benim", timestamp = 1_000L, status = com.example.data.model.MessageStatus.SENT
      ),
      com.example.data.model.ChatMessage(
        id = "m3_new", classId = "c1", studentId = "s3", studentName = "CEM KAYA", studentNumber = "3",
        parentName = "Veli C1", parentEmail = "c1@test.com", isFromTeacher = false, senderName = "Veli C1",
        text = "Ben de yazdım", timestamp = 4_000L, status = com.example.data.model.MessageStatus.SENT
      ),
      // s4: Yalnızca silinmiş/gizlenmiş mesaj var -> NO_MESSAGES (Standart renk!)
      com.example.data.model.ChatMessage(
        id = "m4_del", classId = "c1", studentId = "s4", studentName = "DEFNE ARSLAN", studentNumber = "4",
        parentName = "Veli D", parentEmail = "d@test.com", isFromTeacher = false, senderName = "Veli D",
        text = "Silinen mesaj", timestamp = 500L, status = com.example.data.model.MessageStatus.SENT,
        isDeletedForEveryone = true
      )
    )

    val sorted = helper.buildSortedInboxItems(
      students = listOf(s5Passive, s4, s1, s2, s3),
      chatMessages = msgs
    )

    // Sıralama: s3 (okunmamış t=1000 EN ESKİ) -> s2 (okunmamış t=2000) -> s1 (no 1, okunmuş) -> s4 (no 4, mesajsız) -> s5Passive (bağlı değil)
    assertEquals(listOf("s3", "s2", "s1", "s4", "s5"), sorted.map { it.student.id })

    // Renk durumları: Yeşil (HAS_UNREAD), Sarı (READ_CONVERSATION), Standart (NO_MESSAGES)
    assertEquals(com.example.util.TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD, sorted[0].visualState)
    assertEquals(2, sorted[0].unreadCount)
    assertEquals(1_000L, sorted[0].oldestUnreadTimestamp)
    assertEquals(com.example.util.TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD, sorted[1].visualState)
    assertEquals(com.example.util.TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION, sorted[2].visualState)
    assertEquals(com.example.util.TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES, sorted[3].visualState)
    assertEquals(com.example.util.TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES, sorted[4].visualState)

    // Toplam okunmamış sayısı silinen mesajı saymamalı (s3: 2 + s2: 1 = 3)
    assertEquals(3, helper.countTotalUnreadParentMessages(msgs))

    // UNREAD_ONLY filtresi sadece s3 ve s2'yi döndürmeli
    val unreadOnly = helper.buildSortedInboxItems(
      students = listOf(s1, s2, s3, s4, s5Passive),
      chatMessages = msgs,
      filterMode = com.example.util.TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY
    )
    assertEquals(listOf("s3", "s2"), unreadOnly.map { it.student.id })

    // Çift velili s3 kartına dokununca en eski okunmamış mesaja sahip Veli C2 açılmalı
    val pickedParent = helper.pickPrimaryParentForCardTap(s3, sorted[0].visibleMessages)
    assertEquals("c2@test.com", pickedParent?.email)
  }

  @Test
  fun testUnreadAnnouncementSpotlightRulesAndReTriggers() {
    val helper = com.example.util.UnreadAnnouncementSpotlightHelper

    val student = com.example.data.model.Student(
      id = "stu_10",
      studentNumber = "10",
      fullName = "ZEYNEP DEMİR",
      gender = "Kız",
      parentName = "Ayşe Demir",
      parentEmail = "ayse@test.com"
    )

    val a1Read = com.example.data.model.Announcement(
      id = "a1",
      classId = "c1",
      title = "Okunmuş Duyuru",
      content = "İçerik 1",
      createdAt = 1_000L,
      updatedAt = 1_000L,
      readReceipts = mapOf("Ayşe Demir" to 1_500L)
    )
    val a2UnreadAll = com.example.data.model.Announcement(
      id = "a2",
      classId = "c1",
      title = "Veli Toplantısı",
      content = "Cuma günü saat 15:00'te.",
      createdAt = 2_000L,
      updatedAt = 2_000L
    )
    val a3UnreadSpecific = com.example.data.model.Announcement(
      id = "a3",
      classId = "c1",
      title = "Gezi İzni Anketi",
      content = "Lütfen oylayın.",
      targetType = com.example.data.model.AnnouncementTargetType.SPECIFIC_STUDENTS,
      targetStudentIds = listOf("stu_10"),
      poll = com.example.data.model.AnnouncementPoll(
        id = "p1",
        question = "Katılacak mı?",
        options = listOf(com.example.data.model.PollOption("o1", "Evet"))
      ),
      createdAt = 3_000L,
      updatedAt = 3_000L
    )
    val a4OtherStudent = com.example.data.model.Announcement(
      id = "a4",
      classId = "c1",
      title = "Başka Öğrenciye Özel",
      content = "Gizli",
      targetType = com.example.data.model.AnnouncementTargetType.SPECIFIC_STUDENTS,
      targetStudentIds = listOf("stu_99"),
      createdAt = 4_000L,
      updatedAt = 4_000L
    )

    // Tek okunmamış duyuruda rozet "YENİ DUYURU" olmalı
    val singleState = helper.buildSpotlightState(student, listOf(a1Read, a2UnreadAll, a4OtherStudent))
    assertEquals(1, singleState.unreadCount)
    assertEquals("YENİ DUYURU", singleState.badgeLabel)
    assertEquals("a2", singleState.latestUnread?.id)
    assertFalse(singleState.hasPollInUnread)

    // Çoklu okunmamış duyuruda rozet "YENİ 2 DUYURU" ve en güncel duyuru başta olmalı
    val multiState = helper.buildSpotlightState(student, listOf(a1Read, a2UnreadAll, a3UnreadSpecific, a4OtherStudent))
    assertEquals(2, multiState.unreadCount)
    assertEquals("YENİ 2 DUYURU", multiState.badgeLabel)
    assertEquals("a3", multiState.latestUnread?.id)
    assertTrue(multiState.hasPollInUnread)

    // Yeni açılışta (dismissed boş) ana ekranda zarf gösterilmeli, engelleyici modal varsa gizlenmeli
    assertTrue(helper.shouldShowSpotlight(multiState, emptySet(), isHomeTab = true, hasBlockingModal = false))
    assertFalse(helper.shouldShowSpotlight(multiState, emptySet(), isHomeTab = false, hasBlockingModal = false))
    assertFalse(helper.shouldShowSpotlight(multiState, emptySet(), isHomeTab = true, hasBlockingModal = true))

    // Aynı oturumda kapatıldığında tekrar gösterilmemeli
    val dismissed = multiState.unreadKeys
    assertFalse(helper.shouldShowSpotlight(multiState, dismissed, isHomeTab = true, hasBlockingModal = false))

    // Öğretmen a2 duyurusunu düzenlediğinde (updatedAt değişir) yeni anahtar oluşur ve zarf yeniden açılır
    val a2Edited = a2UnreadAll.copy(isEdited = true, updatedAt = 9_000L)
    val editedState = helper.buildSpotlightState(student, listOf(a1Read, a2Edited, a3UnreadSpecific))
    assertTrue(editedState.hasEditedInUnread)
    assertEquals("a2", editedState.latestUnread?.id)
    assertTrue(helper.shouldShowSpotlight(editedState, dismissed, isHomeTab = true, hasBlockingModal = false))
  }

  @Test
  fun testBatchBookReturnPlanPartialAndFullClassReturn() {
    val s1 = com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "ALİ YILMAZ", gender = "Erkek")
    val s2 = com.example.data.model.Student(id = "s2", studentNumber = "102", fullName = "AYŞE KAYA", gender = "Kız")
    val s3 = com.example.data.model.Student(id = "s3", studentNumber = "103", fullName = "MEHMET DEMİR", gender = "Erkek")
    val studentsById = listOf(s1, s2, s3).associateBy { it.id }

    val book = com.example.data.model.Book(
      id = "book_1",
      registrationNo = 12,
      name = "Küçük Prens",
      pageCount = 120,
      status = "Okunuyor",
      activeAssignments = listOf(
        com.example.data.model.ActiveAssignment("s1", "ALİ YILMAZ", 1_000L),
        com.example.data.model.ActiveAssignment("s2", "AYŞE KAYA", 2_000L),
        com.example.data.model.ActiveAssignment("s3", "MEHMET DEMİR", 3_000L)
      )
    )
    val expectedStars = com.example.util.LibraryPersistenceHelper.calculateReadingStars(120)

    // 1. Kısmi toplu iade (s1 ve s3 aynı gün iade eder, s2 okumaya devam eder)
    val partialPlan = com.example.util.LibraryPersistenceHelper.buildBatchReturnPlan(
      book = book,
      selectedStudentIds = setOf("s1", "s3"),
      studentsById = studentsById,
      returnDate = 10_000L
    )
    assertEquals(listOf("s1", "s3"), partialPlan.entriesToReturn.map { it.studentId })
    assertEquals(listOf("101", "103"), partialPlan.entriesToReturn.map { it.studentNumber })
    assertEquals(listOf(1_000L, 3_000L), partialPlan.entriesToReturn.map { it.startDate })
    assertEquals(listOf("s2"), partialPlan.remainingAssignments.map { it.studentId })
    assertEquals("Okunuyor", partialPlan.nextBookStatus)
    assertEquals(expectedStars, partialPlan.starsPerStudent)
    assertEquals(expectedStars * 2, partialPlan.totalStarsAwarded)

    // 2. Tüm okuyanlar toplu iade edildiğinde kitap "Rafta" durumuna geçmeli
    val fullPlan = com.example.util.LibraryPersistenceHelper.buildBatchReturnPlan(
      book = book,
      selectedStudentIds = setOf("s1", "s2", "s3"),
      studentsById = studentsById,
      returnDate = 12_000L
    )
    assertEquals(3, fullPlan.entriesToReturn.size)
    assertTrue(fullPlan.remainingAssignments.isEmpty())
    assertEquals("Rafta", fullPlan.nextBookStatus)
    assertEquals(expectedStars * 3, fullPlan.totalStarsAwarded)

    // 3. Eski tekil currentStudentId kaydı fallback testi
    val legacyBook = com.example.data.model.Book(
      id = "book_legacy",
      registrationNo = 13,
      name = "Şeker Portakalı",
      pageCount = 180,
      status = "Okunuyor",
      activeAssignments = emptyList(),
      currentStudentId = "s2",
      currentStudentName = "AYŞE KAYA",
      assignmentDate = 4_000L
    )
    val legacyPlan = com.example.util.LibraryPersistenceHelper.buildBatchReturnPlan(
      book = legacyBook,
      selectedStudentIds = setOf("s2"),
      studentsById = studentsById,
      returnDate = 15_000L
    )
    assertEquals(1, legacyPlan.entriesToReturn.size)
    assertEquals("102", legacyPlan.entriesToReturn.first().studentNumber)
    assertEquals(4_000L, legacyPlan.entriesToReturn.first().startDate)
    assertEquals("Rafta", legacyPlan.nextBookStatus)
  }

  @Test
  fun testDailyQuizGradingStarAwardsAndCumulativeMastery() {
    val helper = com.example.util.DailyQuizAnalyticsHelper
    val studentA = com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "ALİ YILMAZ", gender = "Erkek")
    val studentB = com.example.data.model.Student(id = "s2", studentNumber = "102", fullName = "AYŞE KAYA", gender = "Kız")
    val studentC = com.example.data.model.Student(id = "s3", studentNumber = "103", fullName = "MEHMET DEMİR", gender = "Erkek")

    val q1 = com.example.data.model.DailyQuizQuestion(
      id = "q1",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "7 x 8 kaç eder?",
      options = listOf(
        com.example.data.model.DailyQuizOption("o1", "54"),
        com.example.data.model.DailyQuizOption("o2", "56")
      ),
      correctOptionId = "o2",
      categoryId = "matematik",
      starReward = 2
    )
    val q2 = com.example.data.model.DailyQuizQuestion(
      id = "q2",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      prompt = "İstiklal Marşımızın şairi kimdir?",
      correctTextAnswer = "Mehmet Akif Ersoy, Mehmet Akif",
      categoryId = "turkce",
      starReward = 3
    )

    val todayQuiz = com.example.data.model.DailyQuiz(
      id = "quiz_today",
      classId = "c1",
      title = "Bugünün Soruları",
      publishDateKey = "2026-12-01",
      questions = listOf(q1, q2),
      bonusEnabled = true,
      bonusStars = 2,
      bonusCategoryId = "ogretmen_ozel"
    )
    val futureQuiz = todayQuiz.copy(id = "quiz_future", publishDateKey = "2026-12-05")
    val pastQuiz = todayQuiz.copy(id = "quiz_past", publishDateKey = "2026-11-30")

    // 1. Tarih yayın durumu ve görünürlük (ileri tarihli velide gizli olmalı)
    assertEquals(listOf("quiz_today"), helper.findActiveTodayQuizzes(listOf(todayQuiz, futureQuiz, pastQuiz), "2026-12-01").map { it.id })
    assertEquals(listOf("quiz_past"), helper.findPastPublishedQuizzes(listOf(todayQuiz, futureQuiz, pastQuiz), "2026-12-01").map { it.id })
    assertEquals(
      com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED,
      helper.getQuizLifecycleStatus("2026-12-05", "2026-12-01")
    )

    // 2. Türkçe kısa cevap + çoktan seçmeli değerlendirme
    assertTrue(helper.evaluateQuestionAnswer(q1, "o2", ""))
    assertFalse(helper.evaluateQuestionAnswer(q1, "o1", ""))
    assertTrue(helper.evaluateQuestionAnswer(q2, null, "  MEHMET AKİF ERSOY! "))
    assertTrue(helper.evaluateQuestionAnswer(q2, null, "mehmet akif"))
    assertFalse(helper.evaluateQuestionAnswer(q2, null, "Namık Kemal"))

    // 3. Tam puan yapan öğrencide her soru kendi kategorisine + bonus yıldız bonus kategorisine işlenmeli
    val fullPlan = helper.buildSubmissionAndStarPlan(
      quiz = todayQuiz,
      student = studentA,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q1", "matematik", selectedOptionId = "o2", isCorrect = true, earnedStars = 2),
        com.example.data.model.DailyQuestionAnswerRecord("q2", "turkce", typedAnswer = "Mehmet Akif", isCorrect = true, earnedStars = 3)
      ),
      parentEmail = "veli1@example.com",
      parentName = "Veli 1",
      referenceDateKey = "2026-12-01"
    )
    assertEquals("quiz_today_s1", fullPlan.submission.id)
    assertEquals(2, fullPlan.submission.correctCount)
    assertEquals(0, fullPlan.submission.wrongCount)
    assertEquals(5, fullPlan.submission.questionStarsEarned)
    assertEquals(2, fullPlan.submission.bonusStarsEarned)
    assertEquals(7, fullPlan.submission.totalStarsEarned)
    assertEquals(3, fullPlan.starRecords.size)
    assertEquals(2, fullPlan.starRecords.first { it.categoryId == "matematik" }.starCount)
    assertEquals(3, fullPlan.starRecords.first { it.categoryId == "turkce" }.starCount)
    assertEquals(2, fullPlan.starRecords.first { it.categoryId == "ogretmen_ozel" && it.isLuckyBonus }.starCount)

    // 4. Kısmi doğru yapan öğrencide bonus verilmemeli
    val partialPlan = helper.buildSubmissionAndStarPlan(
      quiz = todayQuiz,
      student = studentB,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q1", "matematik", selectedOptionId = "o1", isCorrect = false, earnedStars = 0),
        com.example.data.model.DailyQuestionAnswerRecord("q2", "turkce", typedAnswer = "Mehmet Akif", isCorrect = true, earnedStars = 3)
      ),
      parentEmail = "veli2@example.com",
      parentName = "Veli 2",
      referenceDateKey = "2026-12-01"
    )
    assertEquals(1, partialPlan.submission.correctCount)
    assertEquals(1, partialPlan.submission.wrongCount)
    assertEquals(0, partialPlan.submission.bonusStarsEarned)
    assertEquals(3, partialPlan.submission.totalStarsEarned)
    assertEquals(1, partialPlan.starRecords.size)

    // 5. Birikimli kategori başarısı + Öğretmen tek sayfada sınıf sıralaması (SUPPORT_FIRST)
    val pastSubB = com.example.data.model.DailyQuizSubmission(
      id = "quiz_past_s2",
      quizId = "quiz_past",
      classId = "c1",
      publishDateKey = "2026-11-30",
      studentId = "s2",
      studentName = studentB.fullName,
      studentNumber = studentB.studentNumber,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q1", "matematik", isCorrect = false, earnedStars = 0),
        com.example.data.model.DailyQuestionAnswerRecord("q2", "turkce", isCorrect = true, earnedStars = 3)
      ),
      correctCount = 1,
      wrongCount = 1,
      totalQuestions = 2,
      totalStarsEarned = 3
    )

    val allSubs = listOf(fullPlan.submission, partialPlan.submission, pastSubB)
    val masteryB = helper.computeStudentMastery(studentB, allSubs)
    assertEquals(4, masteryB.totalQuestions)
    assertEquals(2, masteryB.correctCount)
    assertEquals(2, masteryB.wrongCount)
    assertEquals(50, masteryB.accuracyPercent)
    assertEquals("turkce", masteryB.strongestCategory?.categoryId)
    assertEquals(100, masteryB.strongestCategory?.accuracyPercent)
    assertEquals("matematik", masteryB.supportNeededCategory?.categoryId)
    assertEquals(0, masteryB.supportNeededCategory?.accuracyPercent)

    // Matematik filtresi + SUPPORT_FIRST: studentB (%0) en üstte, sonra studentA (%100), sonra veri olmayan studentC
    val classMathRows = helper.computeClassMastery(
      students = listOf(studentA, studentB, studentC),
      allSubmissions = allSubs,
      categoryFilterId = "matematik",
      sortMode = com.example.util.DailyQuizAnalyticsHelper.ClassMasterySortMode.SUPPORT_FIRST
    )
    assertEquals(listOf("s2", "s1", "s3"), classMathRows.map { it.student.id })
    assertEquals(0, classMathRows[0].accuracyPercent)
    assertEquals(100, classMathRows[1].accuracyPercent)
    assertEquals(com.example.util.DailyQuizAnalyticsHelper.MasteryLevel.NO_DATA, classMathRows[2].level)

    // 2 gün üst üste seri hesabı (2026-11-30 ve 2026-12-01)
    assertEquals(2, helper.calculateStreakDays(listOf(partialPlan.submission, pastSubB), "2026-12-01"))
  }

  @Test
  fun testDailyQuizAiScannerOptionCleaningCategoryAndMapping() {
    val parser = com.example.util.DailyQuizAiParser

    // 1. Şık ön ek temizleme (A), B., C:, D-)
    assertEquals("56", parser.cleanOptionText("A) 56"))
    assertEquals("Ankara", parser.cleanOptionText("  b. Ankara  "))
    assertEquals("Üçgen", parser.cleanOptionText("C: Üçgen"))
    assertEquals("Kare", parser.cleanOptionText("d- Kare"))

    // 2. Kategori doğrulama ve yedekleme
    assertEquals("fen_bilimleri", parser.resolveValidCategoryId("fen_bilimleri", "matematik"))
    assertEquals("turkce", parser.resolveValidCategoryId("Türkçe", "matematik"))
    assertEquals("matematik", parser.resolveValidCategoryId("gecersiz_ders", "matematik"))

    // 3. Taslaktan DailyQuizQuestion modeline dönüştürme
    val mcDraft = com.example.util.ScannedQuizQuestionDraft(
      tempId = "scan_0",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "Yukarıdaki şekle göre taralı alan kaç birim karedir?",
      options = listOf("8", "12", "16", "20"),
      correctOptionIndex = 1,
      correctTextAnswer = "",
      suggestedCategoryId = "matematik",
      explanation = "Taralı bölgede 12 birim kare vardır.",
      hasVisualDiagram = true
    )
    val mappedMc = parser.toDailyQuizQuestion(
      draft = mcDraft,
      starReward = 3,
      attachedImageMediaId = "media_scan_1",
      existingQuestionId = "q_fixed_1"
    )
    assertEquals("q_fixed_1", mappedMc.id)
    assertEquals("media_scan_1", mappedMc.imageMediaId)
    assertEquals(3, mappedMc.starReward)
    assertEquals(4, mappedMc.options.size)
    assertEquals(mappedMc.options[1].id, mappedMc.correctOptionId)
    assertEquals("12", mappedMc.options[1].text)
    assertEquals("matematik", mappedMc.categoryId)

    val saDraft = com.example.util.ScannedQuizQuestionDraft(
      tempId = "scan_1",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      prompt = "Türkiye'nin başkenti neresidir?",
      options = emptyList(),
      correctOptionIndex = null,
      correctTextAnswer = "Ankara",
      suggestedCategoryId = "sosyal_bilgiler",
      explanation = "Başkent Ankara'dır.",
      hasVisualDiagram = false
    )
    val mappedSa = parser.toDailyQuizQuestion(draft = saDraft, starReward = 0)
    assertEquals(1, mappedSa.starReward)
    assertNull(mappedSa.correctOptionId)
    assertEquals("Ankara", mappedSa.correctTextAnswer)

    // 4. Doğru şık belirtilmemişse (öğretmen kendisi işaretleyecekse) correctOptionId null kalmalı
    val unmarkedDraft = mcDraft.copy(correctOptionIndex = null)
    val mappedUnmarked = parser.toDailyQuizQuestion(draft = unmarkedDraft, starReward = 2)
    assertNull(mappedUnmarked.correctOptionId)
    assertEquals(4, mappedUnmarked.options.size)
  }

  @Test
  fun testDailyQuizOcrTextParsingTurkishQuestionsAndOptions() {
    val parser = com.example.util.DailyQuizAiParser

    // 1. Çoklu soru + yan yana şıklar (A) ... B) ... / C) ... D) ...) + şekil referansı
    val ocrPage = """
      14
      1. Yukarıdaki şekle göre taralı alan kaç birim karedir?
      A) 8   B) 12
      C) 16   D) 20
      2. Aşağıdaki kelimelerden hangisinin eş anlamlısı yanlış verilmiştir?
      A) Okul - Mektep
      B) Öğretmen - Muallim
      C) Büyük - Küçük
      3. Dünya Güneş etrafında dolanma hareketi yapar.
      A) Doğru   B) Yanlış
    """.trimIndent()

    val drafts = parser.parseOcrTextToQuestions(ocrPage, fallbackCategoryId = "hayat_bilgisi")
    assertEquals(3, drafts.size)

    // Soru 1: Matematik + 4 şık + şekil algılama + doğru cevap öğretmene bırakılmış (null)
    assertEquals(com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE, drafts[0].type)
    assertEquals("Yukarıdaki şekle göre taralı alan kaç birim karedir?", drafts[0].prompt)
    assertEquals(listOf("8", "12", "16", "20"), drafts[0].options)
    assertNull(drafts[0].correctOptionIndex)
    assertEquals("matematik", drafts[0].suggestedCategoryId)
    assertTrue(drafts[0].hasVisualDiagram)

    // Soru 2: Türkçe + 3 şık
    assertEquals(com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE, drafts[1].type)
    assertEquals(listOf("Okul - Mektep", "Öğretmen - Muallim", "Büyük - Küçük"), drafts[1].options)
    assertEquals("turkce", drafts[1].suggestedCategoryId)
    assertFalse(drafts[1].hasVisualDiagram)

    // Soru 3: Doğru / Yanlış + Fen Bilimleri
    assertEquals(com.example.data.model.DailyQuestionType.TRUE_FALSE, drafts[2].type)
    assertEquals(listOf("Doğru", "Yanlış"), drafts[2].options)
    assertEquals("fen_bilimleri", drafts[2].suggestedCategoryId)

    // 2. Numarasız tek kısa cevaplı soru
    val shortOcr = "Türkiye'nin başkenti hangi şehirdir?"
    val shortDrafts = parser.parseOcrTextToQuestions(shortOcr, fallbackCategoryId = "sosyal_bilgiler", singleQuestionHint = true)
    assertEquals(1, shortDrafts.size)
    assertEquals(com.example.data.model.DailyQuestionType.SHORT_ANSWER, shortDrafts[0].type)
    assertEquals("Türkiye'nin başkenti hangi şehirdir?", shortDrafts[0].prompt)
    assertTrue(shortDrafts[0].options.isEmpty())
  }

  @Test
  fun testCommunicationBadgeCountsForParentAndTeacher() {
    val now = 1_750_000_000_000L
    val activeStudent = com.example.data.model.Student(
      id = "s_1",
      studentNumber = "12",
      fullName = "Zeynep Yılmaz",
      gender = "KIZ",
      parentName = "Ayşe Yılmaz",
      parentEmail = "ayse@example.com"
    )

    val announcements = listOf(
      com.example.data.model.Announcement(
        id = "ann_unread_1",
        classId = "cls_1",
        title = "Veli Toplantısı",
        content = "Cuma günü saat 14:00",
        targetType = com.example.data.model.AnnouncementTargetType.ALL_CLASS,
        createdAt = now - 60_000L
      ),
      com.example.data.model.Announcement(
        id = "ann_read",
        classId = "cls_1",
        title = "Okunmuş Duyuru",
        content = "Bilgi",
        targetType = com.example.data.model.AnnouncementTargetType.ALL_CLASS,
        createdAt = now - 120_000L,
        readReceipts = mapOf(
          com.example.util.AnnouncementIdentityHelper.formatStudentParentLabel(activeStudent, "Ayşe Yılmaz") to (now - 10_000L)
        )
      ),
      com.example.data.model.Announcement(
        id = "ann_other_student",
        classId = "cls_1",
        title = "Başka Öğrenciye Özel",
        content = "Özel",
        targetType = com.example.data.model.AnnouncementTargetType.SPECIFIC_STUDENTS,
        targetStudentIds = listOf("s_2"),
        createdAt = now - 30_000L
      )
    )

    val chatMessages = listOf(
      // Veliye gelen 2 okunmamış öğretmen mesajı
      com.example.data.model.ChatMessage(
        id = "m_t_1", classId = "cls_1", studentId = "s_1", studentNumber = "12",
        studentName = "Zeynep Yılmaz", parentName = "Ayşe Yılmaz", parentEmail = "ayse@example.com",
        isFromTeacher = true, senderName = "Öğretmen", text = "Merhaba",
        timestamp = now - 5_000L, status = com.example.data.model.MessageStatus.DELIVERED
      ),
      com.example.data.model.ChatMessage(
        id = "m_t_2", classId = "cls_1", studentId = "s_1", studentNumber = "12",
        studentName = "Zeynep Yılmaz", parentName = "Ayşe Yılmaz", parentEmail = "ayse@example.com",
        isFromTeacher = true, senderName = "Öğretmen", text = "Ödev notu",
        timestamp = now - 3_000L, status = com.example.data.model.MessageStatus.SENT
      ),
      // Okunmuş öğretmen mesajı (sayılmaz)
      com.example.data.model.ChatMessage(
        id = "m_t_read", classId = "cls_1", studentId = "s_1", studentNumber = "12",
        studentName = "Zeynep Yılmaz", parentName = "Ayşe Yılmaz", parentEmail = "ayse@example.com",
        isFromTeacher = true, senderName = "Öğretmen", text = "Eski",
        timestamp = now - 20_000L, status = com.example.data.model.MessageStatus.READ
      ),
      // İleri tarihli planlanmış öğretmen mesajı (velide sayılmaz)
      com.example.data.model.ChatMessage(
        id = "m_t_sched", classId = "cls_1", studentId = "s_1", studentNumber = "12",
        studentName = "Zeynep Yılmaz", parentName = "Ayşe Yılmaz", parentEmail = "ayse@example.com",
        isFromTeacher = true, senderName = "Öğretmen", text = "Yarın gider",
        timestamp = now + 3_600_000L, scheduledFor = now + 3_600_000L,
        status = com.example.data.model.MessageStatus.SENT
      ),
      // Öğretmene gelen 2 okunmamış veli mesajı + 1 okunmuş veli mesajı
      com.example.data.model.ChatMessage(
        id = "m_p_1", classId = "cls_1", studentId = "s_1", studentNumber = "12",
        studentName = "Zeynep Yılmaz", parentName = "Ayşe Yılmaz", parentEmail = "ayse@example.com",
        isFromTeacher = false, senderName = "Ayşe Yılmaz", text = "Teşekkürler",
        timestamp = now - 4_000L, status = com.example.data.model.MessageStatus.DELIVERED
      ),
      com.example.data.model.ChatMessage(
        id = "m_p_2", classId = "cls_1", studentId = "s_2", studentNumber = "15",
        studentName = "Ali Kaya", parentName = "Mehmet Kaya", parentEmail = "mehmet@example.com",
        isFromTeacher = false, senderName = "Mehmet Kaya", text = "Yarın izinli",
        timestamp = now - 2_000L, status = com.example.data.model.MessageStatus.SENT
      ),
      com.example.data.model.ChatMessage(
        id = "m_p_read", classId = "cls_1", studentId = "s_2", studentNumber = "15",
        studentName = "Ali Kaya", parentName = "Mehmet Kaya", parentEmail = "mehmet@example.com",
        isFromTeacher = false, senderName = "Mehmet Kaya", text = "Tamam",
        timestamp = now - 50_000L, status = com.example.data.model.MessageStatus.READ
      )
    )

    val parentCounts = com.example.util.CommunicationBadgeHelper.computeParentBadgeCounts(
      activeStudent = activeStudent,
      announcements = announcements,
      chatMessages = chatMessages,
      currentParentEmail = "ayse@example.com",
      nowMillis = now
    )
    assertEquals(2, parentCounts.unreadMessages)
    assertEquals(1, parentCounts.unreadAnnouncements)
    assertEquals(3, parentCounts.total)

    val teacherNotifications = listOf(
      com.example.data.model.BirizNotification(
        id = "notif_teacher_ann_all_read_1",
        title = "Duyuru Tüm Velilerce Okundu",
        message = "Tamamlandı",
        timestamp = now - 1_000L,
        type = com.example.data.model.NotificationType.ANNOUNCEMENT,
        targetSubPageName = "ILETISIM_DUYURULAR",
        isRead = false
      ),
      com.example.data.model.BirizNotification(
        id = "notif_self_published",
        title = "Yeni Sınıf Duyurusu",
        message = "Kendi yayınladığı",
        timestamp = now - 2_000L,
        type = com.example.data.model.NotificationType.ANNOUNCEMENT,
        targetSubPageName = "ILETISIM_DUYURULAR",
        isRead = true
      ),
      com.example.data.model.BirizNotification(
        id = "notif_star_1",
        title = "Yıldız",
        message = "Alakasız bildirim",
        timestamp = now - 500L,
        type = com.example.data.model.NotificationType.STAR_REWARD,
        targetSubPageName = "YILDIZLAR_SINIFI",
        isRead = false
      )
    )

    val teacherCounts = com.example.util.CommunicationBadgeHelper.computeTeacherBadgeCounts(
      chatMessages = chatMessages,
      notifications = teacherNotifications
    )
    assertEquals(2, teacherCounts.unreadMessages)
    assertEquals(1, teacherCounts.unreadAnnouncements)
    assertEquals(3, teacherCounts.total)

    assertEquals("3", com.example.util.CommunicationBadgeHelper.formatBadgeLabel(3))
    assertEquals("99", com.example.util.CommunicationBadgeHelper.formatBadgeLabel(99))
    assertEquals("99+", com.example.util.CommunicationBadgeHelper.formatBadgeLabel(100))
  }

  @Test
  fun testSpecialDayScheduleOverrideTimelineLiveStatusAndJsonRoundTrip() {
    val baseConfig = com.example.data.model.ScheduleConfig(
      dailyLessonCount = 6,
      firstLessonStartTime = "08:30",
      lessonDurationMinutes = 40,
      recessDurations = listOf(15, 15, 10, 15, 15),
      isLunchBreakActive = true,
      lunchAfterLessonIndex = 4,
      lunchDurationMinutes = 50,
      dayOverrides = mapOf(
        "CUM" to com.example.data.model.DayScheduleOverride(
          lunchDurationMinutes = 65
        ),
        "ÇAR" to com.example.data.model.DayScheduleOverride(
          dailyLessonCount = 5,
          firstLessonStartTime = "09:00"
        )
      )
    )

    val allLessons = com.example.util.ScheduleHelper.generateDefaultWeeklySchedule()

    // 1. Standart Pazartesi: 4. ders 11:50 biter, 50 dk öğle arası -> 11:50-12:40, 5. ders 12:40 başlar
    val mondayTimeline = com.example.util.ScheduleHelper.calculateTimeline(
      config = baseConfig,
      lessonsForDay = allLessons.filter { it.dayOfWeek == "PZT" },
      dayKey = "PZT"
    )
    val mondayLunch = mondayTimeline.filterIsInstance<com.example.data.model.ScheduleTimelineItem.LunchBreakSlot>().single()
    val mondayLesson5 = mondayTimeline.filterIsInstance<com.example.data.model.ScheduleTimelineItem.LessonSlot>().first { it.lessonIndex == 5 }
    assertEquals(50, mondayLunch.durationMinutes)
    assertEquals("11:50", mondayLunch.startTime)
    assertEquals("12:40", mondayLunch.endTime)
    assertEquals("12:40", mondayLesson5.startTime)

    // 2. Özel Cuma (+15 dk öğle arası = 65 dk): 11:50-12:55, 5. ders 12:55 başlar
    val fridayTimeline = com.example.util.ScheduleHelper.calculateTimeline(
      config = baseConfig,
      lessonsForDay = allLessons.filter { it.dayOfWeek == "CUM" },
      dayKey = "CUM"
    )
    val fridayLunch = fridayTimeline.filterIsInstance<com.example.data.model.ScheduleTimelineItem.LunchBreakSlot>().single()
    val fridayLesson5 = fridayTimeline.filterIsInstance<com.example.data.model.ScheduleTimelineItem.LessonSlot>().first { it.lessonIndex == 5 }
    assertEquals(65, fridayLunch.durationMinutes)
    assertEquals("11:50", fridayLunch.startTime)
    assertEquals("12:55", fridayLunch.endTime)
    assertEquals("12:55", fridayLesson5.startTime)

    // 3. Özel Çarşamba (5 ders, 09:00 başlangıç)
    val wedTimeline = com.example.util.ScheduleHelper.calculateTimeline(
      config = baseConfig,
      lessonsForDay = allLessons.filter { it.dayOfWeek == "ÇAR" },
      dayKey = "ÇAR"
    )
    val wedLessons = wedTimeline.filterIsInstance<com.example.data.model.ScheduleTimelineItem.LessonSlot>()
    assertEquals(5, wedLessons.size)
    assertEquals("09:00", wedLessons.first().startTime)

    // 4. Canlı durum: Saat 12:48'de Pazartesi 5. derste, Cuma hâlâ öğle arasında olmalı
    val mondayAt1248 = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.NOVEMBER, 30, 12, 48, 0) // Monday
    }
    val fridayAt1248 = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 4, 12, 48, 0) // Friday
    }
    val monStatus = com.example.util.ScheduleHelper.calculateLiveScheduleStatus(baseConfig, allLessons, mondayAt1248)
    val friStatus = com.example.util.ScheduleHelper.calculateLiveScheduleStatus(baseConfig, allLessons, fridayAt1248)
    assertEquals("LESSON", monStatus.iconType)
    assertEquals(5, monStatus.activeLessonIndex)
    assertEquals("LUNCH", friStatus.iconType)
    assertEquals(7, friStatus.remainingMinutes)

    // 5. İnsan dostu özet metni ve öğle arası önizleme
    assertEquals("Öğle arası 65 dk (+15 dk)", com.example.util.ScheduleHelper.describeDayOverride(baseConfig, "CUM"))
    assertNull(com.example.util.ScheduleHelper.describeDayOverride(baseConfig, "PZT"))
    val monLunchPreview = com.example.util.ScheduleHelper.calculateLunchTimesPreview(baseConfig, "PZT")
    val friLunchPreview = com.example.util.ScheduleHelper.calculateLunchTimesPreview(baseConfig, "CUM")
    assertEquals(Pair("11:50", "12:40"), monLunchPreview)
    assertEquals(Pair("11:50", "12:55"), friLunchPreview)
  }

  @Test
  fun testAnnouncementReadReportSortedNewestToOldest() {
    val s1 = com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "Ali Yılmaz", gender = "Erkek", parentName = "Ayşe Yılmaz")
    val s2 = com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "Beren Kaya", gender = "Kız", parentName = "Mehmet Kaya")
    val s3 = com.example.data.model.Student(id = "s3", studentNumber = "3", fullName = "Can Demir", gender = "Erkek", parentName = "Fatma Demir")
    val s4 = com.example.data.model.Student(id = "s4", studentNumber = "4", fullName = "Deniz Çelik", gender = "Kız", parentName = "Kemal Çelik")

    val ann = com.example.data.model.Announcement(
      id = "ann_1",
      classId = "class_1",
      title = "Kitap Duyurusu",
      content = "İçerik",
      targetType = com.example.data.model.AnnouncementTargetType.ALL_CLASS,
      readReceipts = mapOf(
        "1 Ali Yılmaz Velisi (Ayşe Yılmaz)" to 1_700_000_100_000L, // En eski
        "3 Can Demir Velisi (Fatma Demir)" to 1_700_000_500_000L,   // En yeni
        "2 Beren Kaya Velisi (Mehmet Kaya)" to 1_700_000_300_000L  // Orta
      )
    )

    val rows = com.example.util.AnnouncementIdentityHelper.buildReadReportRows(ann, listOf(s1, s2, s3, s4))
    assertEquals(4, rows.size)
    assertTrue(rows[0].first.contains("Can Demir"))
    assertEquals(1_700_000_500_000L, rows[0].third)
    assertTrue(rows[1].first.contains("Beren Kaya"))
    assertEquals(1_700_000_300_000L, rows[1].third)
    assertTrue(rows[2].first.contains("Ali Yılmaz"))
    assertEquals(1_700_000_100_000L, rows[2].third)
    assertTrue(rows[3].first.contains("Deniz Çelik"))
    assertFalse(rows[3].second)
    assertNull(rows[3].third)
  }

  @Test
  fun testDailyQuizExcelTemplateRoundTripAndAllQuestionTypes() {
    // 1. İki sekmeli .xlsx şablonunu üret ve tekrar ayrıştır (Kılavuz sekmesi karışmamalı)
    val xlsxBytes = com.example.util.DailyQuizExcelHelper.writeTemplateXlsxBytes()
    assertTrue("XLSX bytes must start with ZIP signature PK", xlsxBytes.size > 100 && xlsxBytes[0] == 'P'.code.toByte() && xlsxBytes[1] == 'K'.code.toByte())

    val rawRows = com.example.util.DailyQuizExcelHelper.parseXlsxBytes(xlsxBytes)
    val parsed = com.example.util.DailyQuizExcelHelper.parseSpreadsheetRows(
      rows = rawRows,
      defaultCategoryId = "matematik",
      defaultStarReward = 1,
      sourceFileName = "biriz_gunun_sorulari_sablonu.xlsx"
    )

    assertTrue("Template must have zero skipped rows: ${parsed.skippedRows}", parsed.skippedRows.isEmpty())
    assertEquals("Template must parse exactly 4 sample questions across all 3 types", 4, parsed.items.size)

    // Soru 1: 4 şıklı Çoktan Seçmeli
    val q1 = parsed.items[0].question
    assertEquals(com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE, q1.type)
    assertEquals(4, q1.options.size)
    assertEquals("7", q1.options.firstOrNull { it.id == q1.correctOptionId }?.text)
    assertEquals("hayat_bilgisi", q1.categoryId)
    assertEquals(1, q1.starReward)
    assertTrue(q1.explanation.contains("7 gündür"))

    // Soru 2: 3 şıklı Çoktan Seçmeli (D boş bırakılmış, sütunlar kaymamalı)
    val q2 = parsed.items[1].question
    assertEquals(com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE, q2.type)
    assertEquals(3, q2.options.size)
    assertEquals("42", q2.options.firstOrNull { it.id == q2.correctOptionId }?.text)
    assertEquals("matematik", q2.categoryId)
    assertEquals(2, q2.starReward)

    // Soru 3: Doğru / Yanlış (A-D şık sütunları boş; Doğru Cevap, Ders ve Yıldız kaymamalı)
    val q3 = parsed.items[2].question
    assertEquals(com.example.data.model.DailyQuestionType.TRUE_FALSE, q3.type)
    assertEquals(2, q3.options.size)
    assertEquals("Doğru", q3.options.firstOrNull { it.id == q3.correctOptionId }?.text)
    assertEquals("fen_bilimleri", q3.categoryId)
    assertEquals(1, q3.starReward)

    // Soru 4: Kısa Cevap (A-D şık sütunları boş; cevap, Ders ve Yıldız kaymamalı)
    val q4 = parsed.items[3].question
    assertEquals(com.example.data.model.DailyQuestionType.SHORT_ANSWER, q4.type)
    assertTrue(q4.options.isEmpty())
    assertNull(q4.correctOptionId)
    assertEquals("Ankara", q4.correctTextAnswer)
    assertEquals("sosyal_bilgiler", q4.categoryId)
    assertEquals(2, q4.starReward)

    // 2. Noktalı virgüllü Türkçe CSV, kısaltmalar (ÇS, D/Y, KC), yıldız sınırlama ve hatalı satır atlama testi
    val csv = """
      Soru Türü;Soru Metni;A Şıkkı;B Şıkkı;C Şıkkı;D Şıkkı;Doğru Cevap;Ders / Kategori;Yıldız;Açıklama
      ÇS;3 x 4 kaçtır?;10;12;14;;12;Mat;15;Çarpım tablosu
      D/Y;Su 100 derecede donar.;;;;;Yanlış;Fen;;0 derecede donar
      KC;Alfabemizde kaç harf vardır?;;;;;29;Türkçe;3;
      ÇS;Tek şıklı bozuk soru;Sadece A;;;;A;Matematik;1;
    """.trimIndent()

    val csvRows = com.example.util.DailyQuizExcelHelper.parseCsvBytes(csv.toByteArray(Charsets.UTF_8))
    val csvParsed = com.example.util.DailyQuizExcelHelper.parseSpreadsheetRows(
      rows = csvRows,
      defaultCategoryId = "hayat_bilgisi",
      defaultStarReward = 2
    )

    assertEquals(3, csvParsed.items.size)
    assertEquals(1, csvParsed.skippedRows.size)

    // ÇS metinle eşleşen cevap + yıldız max 10'a kırpılmalı
    val c1 = csvParsed.items[0].question
    assertEquals(com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE, c1.type)
    assertEquals("12", c1.options.firstOrNull { it.id == c1.correctOptionId }?.text)
    assertEquals("matematik", c1.categoryId)
    assertEquals(10, c1.starReward)

    // D/Y Yanlış + boş yıldız varsayılana düşmeli
    val c2 = csvParsed.items[1].question
    assertEquals(com.example.data.model.DailyQuestionType.TRUE_FALSE, c2.type)
    assertEquals("Yanlış", c2.options.firstOrNull { it.id == c2.correctOptionId }?.text)
    assertEquals("fen_bilimleri", c2.categoryId)
    assertEquals(2, c2.starReward)

    // KC
    val c3 = csvParsed.items[2].question
    assertEquals(com.example.data.model.DailyQuestionType.SHORT_ANSWER, c3.type)
    assertEquals("29", c3.correctTextAnswer)
    assertEquals("turkce", c3.categoryId)
    assertEquals(3, c3.starReward)
  }

  @Test
  fun testDailyQuizLateSubmissionZeroStarsStatisticsAndStreakFairness() {
    val student = com.example.data.model.Student(
      id = "stu_1",
      studentNumber = "10",
      fullName = "Ece Kaya",
      gender = "Kız"
    )
    val qMat = com.example.data.model.DailyQuizQuestion(
      id = "q_mat",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      prompt = "5 + 7 kaçtır?",
      correctTextAnswer = "12",
      categoryId = "matematik",
      starReward = 2
    )
    val qFen = com.example.data.model.DailyQuizQuestion(
      id = "q_fen",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      prompt = "Su kaç derecede kaynar?",
      correctTextAnswer = "100",
      categoryId = "fen_bilimleri",
      starReward = 3
    )

    val yesterdayQuiz = com.example.data.model.DailyQuiz(
      id = "quiz_yesterday",
      classId = "cls_1",
      title = "Dünün Soruları",
      publishDateKey = "2026-12-02",
      questions = listOf(qMat, qFen),
      bonusEnabled = true,
      bonusStars = 2,
      createdAt = 1000L
    )
    val todayQuizOld = com.example.data.model.DailyQuiz(
      id = "quiz_today_1",
      classId = "cls_1",
      title = "Sabah Grubu",
      publishDateKey = "2026-12-03",
      questions = listOf(qMat),
      bonusEnabled = true,
      bonusStars = 2,
      createdAt = 2000L,
      updatedAt = 2000L
    )
    val todayQuizNew = com.example.data.model.DailyQuiz(
      id = "quiz_today_2",
      classId = "cls_1",
      title = "Öğleden Sonra Grubu",
      publishDateKey = "2026-12-03",
      questions = listOf(qFen),
      bonusEnabled = true,
      bonusStars = 2,
      createdAt = 3000L,
      updatedAt = 3000L
    )

    // 1. Dünün görevini bugün (2026-12-03) çözerse: 0 yıldız, 0 bonus, 0 starRecords, ama istatistikler tam!
    val latePlan = com.example.util.DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
      quiz = yesterdayQuiz,
      student = student,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_mat", "matematik", isCorrect = true, earnedStars = 2),
        com.example.data.model.DailyQuestionAnswerRecord("q_fen", "fen_bilimleri", isCorrect = true, earnedStars = 3)
      ),
      parentEmail = "veli@example.com",
      parentName = "Ayşe Kaya",
      referenceDateKey = "2026-12-03"
    )
    assertTrue("Past quiz solved later must be marked late", latePlan.submission.isLateSubmission)
    assertEquals("Late submission must award 0 question stars", 0, latePlan.submission.questionStarsEarned)
    assertEquals("Late submission must award 0 bonus stars", 0, latePlan.submission.bonusStarsEarned)
    assertEquals("Late submission must award 0 total stars", 0, latePlan.submission.totalStarsEarned)
    assertTrue("Late submission must emit NO StarRewardRecord entries", latePlan.starRecords.isEmpty())
    assertEquals("Late submission must preserve correct count", 2, latePlan.submission.correctCount)
    assertEquals("Late submission must preserve accuracy", 100, latePlan.submission.accuracyPercent)

    // 2. Bugünün görevini bugün çözerse: tam yıldız + bonus + starRecords!
    val onTimePlan = com.example.util.DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
      quiz = todayQuizNew,
      student = student,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_fen", "fen_bilimleri", isCorrect = true, earnedStars = 3)
      ),
      parentEmail = "veli@example.com",
      parentName = "Ayşe Kaya",
      referenceDateKey = "2026-12-03"
    )
    assertFalse("Today quiz solved today must not be late", onTimePlan.submission.isLateSubmission)
    assertEquals(3, onTimePlan.submission.questionStarsEarned)
    assertEquals(2, onTimePlan.submission.bonusStarsEarned)
    assertEquals(5, onTimePlan.submission.totalStarsEarned)
    assertEquals(2, onTimePlan.starRecords.size)

    // 3. Birikimli istatistikte hem telafi hem bugünkü cevaplar görünmeli; seri yalnızca zamanında çözülen 1 günü saymalı!
    val allSubs = listOf(latePlan.submission, onTimePlan.submission)
    val mastery = com.example.util.DailyQuizAnalyticsHelper.computeStudentMastery(
      student = student,
      allSubmissions = allSubs
    )
    assertEquals("Both late and on-time questions must count in stats", 3, mastery.totalQuestions)
    assertEquals(3, mastery.correctCount)
    assertEquals(100, mastery.accuracyPercent)
    assertEquals("Only on-time stars should be summed", 5, mastery.totalStarsEarned)

    val streak = com.example.util.DailyQuizAnalyticsHelper.calculateStreakDays(allSubs, todayKey = "2026-12-03")
    assertEquals("Late submission from yesterday must NOT artificially extend streak", 1, streak)

    // 4. Veli sıralaması: Bugünün çözülmemişleri en üstte (yeni üstte), çözülen altta; kaçırılanlar ayrı listede
    val sortedToday = com.example.util.DailyQuizAnalyticsHelper.sortTodayQuizzesForParent(
      todayQuizzes = listOf(todayQuizOld, todayQuizNew),
      solvedQuizIds = setOf(todayQuizNew.id)
    )
    assertEquals("Unsolved today quiz must appear first", todayQuizOld.id, sortedToday.first().id)
    assertEquals("Solved today quiz must appear below unsolved", todayQuizNew.id, sortedToday.last().id)

    val missed = com.example.util.DailyQuizAnalyticsHelper.findMissedPastQuizzes(
      quizzes = listOf(yesterdayQuiz, todayQuizOld, todayQuizNew),
      solvedQuizIds = setOf(todayQuizNew.id),
      todayKey = "2026-12-03"
    )
    assertEquals(1, missed.size)
    assertEquals(yesterdayQuiz.id, missed.first().id)
  }

  @Test
  fun testLibraryFirstReadOnlyStarRewardPolicy() {
    val book = com.example.data.model.Book(
      id = "book_kp",
      registrationNo = 12,
      name = "Küçük Prens",
      author = "Antoine de Saint-Exupéry",
      pageCount = 120,
      status = "Okunuyor",
      activeAssignments = listOf(
        com.example.data.model.ActiveAssignment(studentId = "stu_1", studentName = "Ali Yılmaz", assignmentDate = 1_700_000_000_000L),
        com.example.data.model.ActiveAssignment(studentId = "stu_2", studentName = "Zeynep Demir", assignmentDate = 1_700_000_100_000L),
        com.example.data.model.ActiveAssignment(studentId = "stu_3", studentName = "Ege Kaya", assignmentDate = 1_700_000_200_000L)
      )
    )
    val studentsById = mapOf(
      "stu_1" to com.example.data.model.Student(id = "stu_1", studentNumber = "1", fullName = "Ali Yılmaz", gender = "Erkek"),
      "stu_2" to com.example.data.model.Student(id = "stu_2", studentNumber = "2", fullName = "Zeynep Demir", gender = "Kız"),
      "stu_3" to com.example.data.model.Student(id = "stu_3", studentNumber = "3", fullName = "Ege Kaya", gender = "Erkek")
    )

    // Ali kitabı ID ile 2 kez, Zeynep ise farklı kitap ID'si ama Türkçe büyük/küçük harfli aynı kitap adıyla 1 kez daha önce okudu.
    // Ege bu kitabı ilk kez okuyor.
    val pastRecords = listOf(
      com.example.data.model.ReadingRecord(
        id = "rec_1", bookId = "book_kp", bookName = "Küçük Prens", pageCount = 120,
        studentId = "stu_1", studentName = "Ali Yılmaz", startDate = 1_690_000_000_000L, endDate = 1_690_500_000_000L, earnedStars = 3
      ),
      com.example.data.model.ReadingRecord(
        id = "rec_2", bookId = "book_kp", bookName = "Küçük Prens", pageCount = 120,
        studentId = "stu_1", studentName = "Ali Yılmaz", startDate = 1_695_000_000_000L, endDate = 1_695_500_000_000L, earnedStars = 0
      ),
      com.example.data.model.ReadingRecord(
        id = "rec_3", bookId = "old_copy_id", bookName = "küçük prens", pageCount = 120,
        studentId = "stu_2", studentName = "Zeynep Demir", startDate = 1_692_000_000_000L, endDate = 1_692_500_000_000L, earnedStars = 3
      )
    )

    assertEquals(2, com.example.util.LibraryPersistenceHelper.countPreviousReadsForBook(pastRecords, "stu_1", book.id, book.name))
    assertTrue(com.example.util.LibraryPersistenceHelper.hasStudentPreviouslyReadBook(pastRecords, "stu_1", book.id, book.name))
    assertEquals(1, com.example.util.LibraryPersistenceHelper.countPreviousReadsForBook(pastRecords, "stu_2", book.id, book.name))
    assertTrue(com.example.util.LibraryPersistenceHelper.hasStudentPreviouslyReadBook(pastRecords, "stu_2", book.id, book.name))
    assertEquals(0, com.example.util.LibraryPersistenceHelper.countPreviousReadsForBook(pastRecords, "stu_3", book.id, book.name))
    assertFalse(com.example.util.LibraryPersistenceHelper.hasStudentPreviouslyReadBook(pastRecords, "stu_3", book.id, book.name))

    val expectedBaseStars = com.example.util.LibraryPersistenceHelper.calculateReadingStars(120)
    assertTrue(expectedBaseStars > 0)

    val plan = com.example.util.LibraryPersistenceHelper.buildBatchReturnPlan(
      book = book,
      selectedStudentIds = setOf("stu_1", "stu_2", "stu_3"),
      studentsById = studentsById,
      returnDate = 1_700_500_000_000L,
      existingRecords = pastRecords
    )

    assertEquals(3, plan.entriesToReturn.size)
    assertEquals(2, plan.repeatReadCount)
    assertEquals(expectedBaseStars, plan.totalStarsAwarded)
    assertEquals("Rafta", plan.nextBookStatus)

    val aliEntry = plan.entriesToReturn.first { it.studentId == "stu_1" }
    val zeynepEntry = plan.entriesToReturn.first { it.studentId == "stu_2" }
    val egeEntry = plan.entriesToReturn.first { it.studentId == "stu_3" }

    assertTrue(aliEntry.alreadyReadBefore)
    assertEquals(0, aliEntry.starsToAward)
    assertTrue(zeynepEntry.alreadyReadBefore)
    assertEquals(0, zeynepEntry.starsToAward)
    assertFalse(egeEntry.alreadyReadBefore)
    assertEquals(expectedBaseStars, egeEntry.starsToAward)
  }

  @Test
  fun testDailyQuizDateRangeStarWindowAndDeadlineExtension() {
    val student = com.example.data.model.Student(
      id = "stu_range_1",
      studentNumber = "14",
      fullName = "Ertuğrul Aydın",
      gender = "Erkek"
    )
    val qMat = com.example.data.model.DailyQuizQuestion(
      id = "q_range_mat",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "12 x 4 = ?",
      categoryId = "matematik",
      starReward = 2
    )
    val multiDayQuiz = com.example.data.model.DailyQuiz(
      id = "quiz_range_1",
      classId = "cls_4d",
      title = "Hafta Sonu Tekrarı",
      publishDateKey = "2026-12-05",
      endDateKey = "2026-12-08",
      questions = listOf(qMat),
      bonusEnabled = true,
      bonusStars = 2
    )
    val legacySingleDayQuiz = com.example.data.model.DailyQuiz(
      id = "quiz_legacy_1",
      classId = "cls_4d",
      title = "Eski Tek Günlük Görev",
      publishDateKey = "2026-12-05",
      endDateKey = "", // Eski kayıt: bitiş tarihi boş -> başlangıç tarihine eşit sayılır
      questions = listOf(qMat),
      bonusEnabled = true,
      bonusStars = 1
    )

    // 1. Geriye dönük uyumluluk: endDateKey boşsa effectiveEndDateKey == publishDateKey
    assertEquals("2026-12-05", legacySingleDayQuiz.effectiveEndDateKey)
    assertFalse(legacySingleDayQuiz.isMultiDay)
    assertTrue(multiDayQuiz.isMultiDay)
    assertEquals("2026-12-08", multiDayQuiz.effectiveEndDateKey)

    // 2. Başlangıçtan önce (12-04): SCHEDULED
    assertEquals(
      com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED,
      com.example.util.DailyQuizAnalyticsHelper.getQuizLifecycleStatus(multiDayQuiz, "2026-12-04")
    )
    assertTrue(
      com.example.util.DailyQuizAnalyticsHelper.findActiveTodayQuizzes(listOf(multiDayQuiz), "2026-12-04").isEmpty()
    )

    // 3. Başlangıç (12-05), ara gün (12-06) ve son gün (12-08) dahil: ACTIVE_TODAY ve yıldızlı!
    listOf("2026-12-05", "2026-12-06", "2026-12-08").forEach { activeDay ->
      assertEquals(
        "Quiz must be ACTIVE_TODAY on $activeDay",
        com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY,
        com.example.util.DailyQuizAnalyticsHelper.getQuizLifecycleStatus(multiDayQuiz, activeDay)
      )
      assertFalse(
        "Quiz must NOT be late on $activeDay",
        com.example.util.DailyQuizAnalyticsHelper.isQuizLate(multiDayQuiz, activeDay)
      )
      val plan = com.example.util.DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
        quiz = multiDayQuiz,
        student = student,
        answers = listOf(
          com.example.data.model.DailyQuestionAnswerRecord("q_range_mat", "matematik", isCorrect = true, earnedStars = 2)
        ),
        parentEmail = "veli@example.com",
        parentName = "Veli",
        referenceDateKey = activeDay
      )
      assertFalse(plan.submission.isLateSubmission)
      assertEquals(2, plan.submission.questionStarsEarned)
      assertEquals(2, plan.submission.bonusStarsEarned)
      assertEquals(4, plan.submission.totalStarsEarned)
      assertEquals(2, plan.starRecords.size)
    }

    // 4. Bitiş tarihinden sonra (12-09): PAST -> Telafi çözümü, 0 yıldız ama istatistikler tam!
    assertEquals(
      com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.PAST,
      com.example.util.DailyQuizAnalyticsHelper.getQuizLifecycleStatus(multiDayQuiz, "2026-12-09")
    )
    assertTrue(com.example.util.DailyQuizAnalyticsHelper.isQuizLate(multiDayQuiz, "2026-12-09"))
    val afterDeadlinePlan = com.example.util.DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
      quiz = multiDayQuiz,
      student = student,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_range_mat", "matematik", isCorrect = true, earnedStars = 2)
      ),
      parentEmail = "veli@example.com",
      parentName = "Veli",
      referenceDateKey = "2026-12-09"
    )
    assertTrue(afterDeadlinePlan.submission.isLateSubmission)
    assertEquals(0, afterDeadlinePlan.submission.totalStarsEarned)
    assertTrue(afterDeadlinePlan.starRecords.isEmpty())
    assertEquals(1, afterDeadlinePlan.submission.correctCount)

    // 5. Süresi dolmuş (legacy 12-05) bir etkinliğin bitiş süresi öğretmen tarafından 12-07'ye uzatıldığında
    // 12-06 tarihinde yeniden aktif yıldızlı görevlere döner ve çözmeyen öğrenciler yıldız kazanabilir!
    assertTrue(
      com.example.util.DailyQuizAnalyticsHelper.findActiveTodayQuizzes(listOf(legacySingleDayQuiz), "2026-12-06").isEmpty()
    )
    assertEquals(
      1,
      com.example.util.DailyQuizAnalyticsHelper.findPastPublishedQuizzes(listOf(legacySingleDayQuiz), "2026-12-06").size
    )
    val extendedQuiz = legacySingleDayQuiz.copy(endDateKey = "2026-12-07")
    assertEquals(
      1,
      com.example.util.DailyQuizAnalyticsHelper.findActiveTodayQuizzes(listOf(extendedQuiz), "2026-12-06").size
    )
    val extendedPlan = com.example.util.DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
      quiz = extendedQuiz,
      student = student,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_range_mat", "matematik", isCorrect = true, earnedStars = 2)
      ),
      parentEmail = "veli@example.com",
      parentName = "Veli",
      referenceDateKey = "2026-12-06"
    )
    assertFalse(extendedPlan.submission.isLateSubmission)
    assertEquals(3, extendedPlan.submission.totalStarsEarned) // 2 soru + 1 bonus

    // 6. Geri sayım etiketi ve tarih yardımcıları kontrolü
    assertEquals("2026-12-08", com.example.util.DailyQuizAnalyticsHelper.addDaysToDateKey("2026-12-05", 3))
    assertEquals(3, com.example.util.DailyQuizAnalyticsHelper.daysBetweenDateKeys("2026-12-05", "2026-12-08"))
    assertEquals("Bugün Son Gün!", com.example.util.DailyQuizAnalyticsHelper.formatDeadlineCountdownLabel("2026-12-05", "2026-12-05"))
    assertEquals("Yarın Son Gün (06.12.2026)", com.example.util.DailyQuizAnalyticsHelper.formatDeadlineCountdownLabel("2026-12-06", "2026-12-05"))
    assertEquals("Son Gün: 08.12.2026 (3 gün kaldı)", com.example.util.DailyQuizAnalyticsHelper.formatDeadlineCountdownLabel("2026-12-08", "2026-12-05"))
  }

  @Test
  fun testFirestoreQuotaGuardDetectionAndCooldowns() {
    com.example.util.FirestoreQuotaGuard.reset()
    try {
      assertTrue(com.example.util.FirestoreQuotaGuard.isQuotaHttpCode(429))
      assertFalse(com.example.util.FirestoreQuotaGuard.isQuotaHttpCode(200))
      assertFalse(com.example.util.FirestoreQuotaGuard.isQuotaHttpCode(500))

      assertTrue(
        com.example.util.FirestoreQuotaGuard.isQuotaExceededError(
          RuntimeException("RESOURCE_EXHAUSTED: Quota exceeded.")
        )
      )
      assertTrue(
        com.example.util.FirestoreQuotaGuard.isQuotaExceededError(
          IllegalStateException("Outer", RuntimeException("You have gone over your daily usage limits"))
        )
      )
      assertFalse(
        com.example.util.FirestoreQuotaGuard.isQuotaExceededError(
          RuntimeException("PERMISSION_DENIED")
        )
      )

      val t0 = 1_700_000_000_000L
      assertFalse(com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown(t0))
      assertFalse(com.example.util.FirestoreQuotaGuard.isBackgroundCoolingDown(t0))

      com.example.util.FirestoreQuotaGuard.recordQuotaExceeded("unit_test", nowMs = t0)
      assertTrue(com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown(t0 + 60_000L))
      assertFalse(
        com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown(
          t0 + com.example.util.FirestoreQuotaGuard.FOREGROUND_COOLDOWN_MS + 1L
        )
      )
      // Background cooldown lasts much longer (60m) to stop WorkManager spikes
      assertTrue(
        com.example.util.FirestoreQuotaGuard.isBackgroundCoolingDown(
          t0 + com.example.util.FirestoreQuotaGuard.FOREGROUND_COOLDOWN_MS + 10_000L
        )
      )
      assertFalse(
        com.example.util.FirestoreQuotaGuard.isBackgroundCoolingDown(
          t0 + com.example.util.FirestoreQuotaGuard.BACKGROUND_COOLDOWN_MS + 1L
        )
      )
    } finally {
      com.example.util.FirestoreQuotaGuard.reset()
    }
  }

  @Test
  fun testFirestoreListenerHubGraceKeepAlivePreventsReRead() {
    com.example.util.FirestoreListenerHub.clearAll()
    var upstreamCreations = 0
    var upstreamRemovals = 0
    var emitFn: ((List<String>) -> Unit)? = null
    val receivedA = mutableListOf<List<String>>()
    val receivedB = mutableListOf<List<String>>()

    val regA = com.example.util.FirestoreListenerHub.subscribe<List<String>>(
      key = "daily_quizzes:class_keepalive",
      keepAliveMs = 300L,
      createUpstream = { emit ->
        upstreamCreations++
        emitFn = emit
        com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
      },
      onUpdate = { receivedA.add(it) }
    )

    assertEquals(1, upstreamCreations)
    emitFn?.invoke(listOf("quiz_1", "quiz_2"))
    assertEquals(listOf(listOf("quiz_1", "quiz_2")), receivedA)
    assertTrue(com.example.util.FirestoreListenerHub.hasWarmCachedValue("daily_quizzes:class_keepalive"))

    // Ekran değiştirildiğinde (subscriber 0'a düştüğünde) 300ms sıcak pencere içinde upstream kapatılmamalı
    regA?.remove()
    assertEquals(0, upstreamRemovals)
    assertEquals(1, com.example.util.FirestoreListenerHub.activeChannelCount())

    // Kısa süre içinde geri dönüldüğünde yeni Firestore okuması yapılmadan son değer anında verilmeli
    val regB = com.example.util.FirestoreListenerHub.subscribe<List<String>>(
      key = "daily_quizzes:class_keepalive",
      keepAliveMs = 300L,
      createUpstream = { _ ->
        upstreamCreations++
        com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
      },
      onUpdate = { receivedB.add(it) }
    )
    assertEquals(1, upstreamCreations)
    assertEquals(listOf(listOf("quiz_1", "quiz_2")), receivedB)

    // Tekrar ayrılıp 300ms pencere dolduğunda upstream temizce kapatılmalı
    regB?.remove()
    Thread.sleep(450L)
    assertEquals(1, upstreamRemovals)
    assertEquals(0, com.example.util.FirestoreListenerHub.activeChannelCount())

    // clearClass sıcak bekleyen kanalları beklemeden hemen kapatmalı
    val regC = com.example.util.FirestoreListenerHub.subscribe<List<String>>(
      key = "daily_quizzes:class_clear_now",
      keepAliveMs = 5_000L,
      createUpstream = { _ ->
        com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
      },
      onUpdate = {}
    )
    regC?.remove()
    assertEquals(1, upstreamRemovals)
    com.example.util.FirestoreListenerHub.clearClass("class_clear_now")
    assertEquals(2, upstreamRemovals)
    assertEquals(0, com.example.util.FirestoreListenerHub.activeChannelCount())
  }

  @Test
  fun testFirestoreListenerHubForegroundWarmCacheAndBackgroundDetach() {
    com.example.util.FirestoreListenerHub.clearAll()
    try {
      var upstreamCreations = 0
      var upstreamRemovals = 0
      var emitFn: ((List<String>) -> Unit)? = null

      // Uygulama ön plandayken kısa sekme dönüşünde (keepAliveMs içinde) sıcak önbellek korunmalı
      com.example.util.FirestoreListenerHub.onAppForegroundChanged(true)
      val reg1 = com.example.util.FirestoreListenerHub.subscribe<List<String>>(
        key = "stars_students:class_fg:std_1",
        keepAliveMs = 200L,
        createUpstream = { emit ->
          upstreamCreations++
          emitFn = emit
          com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
        },
        onUpdate = {}
      )
      emitFn?.invoke(listOf("star_1"))
      reg1?.remove()

      Thread.sleep(60L)
      assertEquals(0, upstreamRemovals)
      assertEquals(1, com.example.util.FirestoreListenerHub.activeChannelCount())

      // Sekmeye kısa sürede geri dönüldüğünde yeni Firestore okuması olmadan sıcak veri verilmeli
      val receivedOnReturn = mutableListOf<List<String>>()
      val reg2 = com.example.util.FirestoreListenerHub.subscribe<List<String>>(
        key = "stars_students:class_fg:std_1",
        keepAliveMs = 200L,
        createUpstream = { _ ->
          upstreamCreations++
          com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
        },
        onUpdate = { receivedOnReturn.add(it) }
      )
      assertEquals(1, upstreamCreations)
      assertEquals(listOf(listOf("star_1")), receivedOnReturn)
      reg2?.remove()

      // Ön planda keepAliveMs dolunca boştaki alt ekran dinleyicisi kota için temizce kapanmalı
      Thread.sleep(320L)
      assertEquals(1, upstreamRemovals)
      assertEquals(0, com.example.util.FirestoreListenerHub.activeChannelCount())

      // Arka plana geçişte aktif boştaki kanal da temizce kapanmalı
      val reg3 = com.example.util.FirestoreListenerHub.subscribe<List<String>>(
        key = "stars_students:class_fg:std_2",
        keepAliveMs = 200L,
        createUpstream = { _ ->
          com.google.firebase.firestore.ListenerRegistration { upstreamRemovals++ }
        },
        onUpdate = {}
      )
      reg3?.remove()
      com.example.util.FirestoreListenerHub.onAppForegroundChanged(false)
      Thread.sleep(320L)
      assertEquals(2, upstreamRemovals)
      assertEquals(0, com.example.util.FirestoreListenerHub.activeChannelCount())
    } finally {
      com.example.util.FirestoreListenerHub.onAppForegroundChanged(false)
      com.example.util.FirestoreListenerHub.clearAll()
    }
  }

  @Test
  fun testBackgroundSyncDailySlotsAndJitter() {
    fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
      return java.util.Calendar.getInstance().apply {
        set(year, month, day, hour, minute, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    // 1. 09:30 -> bir sonraki slot 12:00 (+3 dk jitter = 12:03 -> 153 dk)
    val t0930 = millisAt(2026, java.util.Calendar.DECEMBER, 5, 9, 30)
    val delayTo12 = com.example.util.BackgroundNotificationSyncHelper.computeNextBackgroundSlotDelayMs(
      nowMillis = t0930,
      jitterMillis = 3L * 60_000L
    )
    assertEquals(153L * 60_000L, delayTo12)

    // 2. 12:10 -> bir sonraki slot 16:00 (+2 dk jitter = 16:02 -> 232 dk)
    val t1210 = millisAt(2026, java.util.Calendar.DECEMBER, 5, 12, 10)
    val delayTo16 = com.example.util.BackgroundNotificationSyncHelper.computeNextBackgroundSlotDelayMs(
      nowMillis = t1210,
      jitterMillis = 2L * 60_000L
    )
    assertEquals(232L * 60_000L, delayTo16)

    // 3. 16:30 -> bir sonraki slot 20:00 (+0 dk jitter = 20:00 -> 210 dk)
    val t1630 = millisAt(2026, java.util.Calendar.DECEMBER, 5, 16, 30)
    val delayTo20 = com.example.util.BackgroundNotificationSyncHelper.computeNextBackgroundSlotDelayMs(
      nowMillis = t1630,
      jitterMillis = 0L
    )
    assertEquals(210L * 60_000L, delayTo20)

    // 4. 20:15 -> bir sonraki slot yarın 12:00 (+0 dk jitter -> 15 saat 45 dk = 945 dk)
    val t2015 = millisAt(2026, java.util.Calendar.DECEMBER, 5, 20, 15)
    val delayNextDay12 = com.example.util.BackgroundNotificationSyncHelper.computeNextBackgroundSlotDelayMs(
      nowMillis = t2015,
      jitterMillis = 0L
    )
    assertEquals(945L * 60_000L, delayNextDay12)

    // 5. Aktif slot anahtarı sadece 12/16/20 penceresinde dolu dönmeli, gece veya 09:30'da null dönmeli
    assertNull(com.example.util.BackgroundNotificationSyncHelper.resolveActiveDailySlotKey(t0930))
    assertEquals(
      "2026-12-05_12",
      com.example.util.BackgroundNotificationSyncHelper.resolveActiveDailySlotKey(t1210)
    )
    assertEquals(
      "2026-12-05_16",
      com.example.util.BackgroundNotificationSyncHelper.resolveActiveDailySlotKey(t1630)
    )
    assertEquals(
      "2026-12-05_20",
      com.example.util.BackgroundNotificationSyncHelper.resolveActiveDailySlotKey(t2015)
    )
  }

  @Test
  fun testCloudflarePushRelayPayloadBuilders() {
    val registerPayload = com.example.util.CloudflarePushRelayHelper.buildRegisterRequest(
      classId = "class_4D/test",
      token = "fcm_sample_token_1234567890",
      role = "PARENT",
      email = " Veli@Example.COM ",
      studentIds = listOf("std_1", "std_1", " ", "std_2")
    )
    assertEquals("class_4Dtest", registerPayload.classId)
    assertEquals("fcm_sample_token_1234567890", registerPayload.token)
    assertEquals("parent", registerPayload.role)
    assertEquals("veli@example.com", registerPayload.email)
    assertEquals(listOf("std_1", "std_2"), registerPayload.studentIds)

    val notifyPayload = com.example.util.CloudflarePushRelayHelper.buildNotifyRequest(
      classId = "class_4D",
      targetRole = "parent",
      targetStudentIds = listOf("std_1"),
      title = "⭐ Yeni Yıldız Ödülü",
      body = "Ali +2 yıldız kazandı",
      type = com.example.data.model.NotificationType.STAR_REWARD,
      notifId = "star_99",
      targetSubPage = "YILDIZLAR",
      targetId = "std_1"
    )
    assertEquals("class_4D", notifyPayload.classId)
    assertEquals("parent", notifyPayload.targetRole)
    assertEquals("STAR_REWARD", notifyPayload.type)
    assertEquals("star_99", notifyPayload.notifId)
    assertEquals("YILDIZLAR", notifyPayload.targetSubPage)
    assertEquals("std_1", notifyPayload.targetId)
    assertEquals(listOf("std_1"), notifyPayload.targetStudentIds)
  }

  @Test
  fun testLibraryMovementsExcelSortAndFilter() {
    val cal = java.util.Calendar.getInstance()
    cal.set(2026, java.util.Calendar.DECEMBER, 5, 12, 0, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    val nowMs = cal.timeInMillis
    val twoDaysAgo = nowMs - 2L * 86_400_000L
    val fiveDaysAgo = nowMs - 5L * 86_400_000L

    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "Ali Yılmaz", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "Zeynep Kaya", gender = "Kız")
    )
    val books = listOf(
      com.example.data.model.Book(
        id = "b1",
        registrationNo = 10,
        name = "Küçük Prens",
        author = "Antoine de Saint-Exupery",
        pageCount = 96,
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment(studentId = "s2", studentName = "Zeynep Kaya", assignmentDate = twoDaysAgo)
        )
      ),
      com.example.data.model.Book(
        id = "b2",
        registrationNo = 11,
        name = "Şeker Portakalı",
        author = "Vasconcelos",
        pageCount = 180
      )
    )
    val records = listOf(
      com.example.data.model.ReadingRecord(
        id = "r1",
        bookId = "b2",
        bookName = "Şeker Portakalı",
        pageCount = 180,
        studentId = "s1",
        studentName = "Ali Yılmaz",
        startDate = fiveDaysAgo,
        endDate = twoDaysAgo,
        earnedStars = 15,
        createdAt = twoDaysAgo
      )
    )

    val allRows = com.example.util.LibraryReadingAnalyticsHelper.buildUnifiedRows(books, records, students)
    assertEquals(2, allRows.size)

    // Yazar adıyla arama çalışmalı
    val authorMatch = com.example.util.LibraryReadingAnalyticsHelper.applyFiltersAndSort(
      rows = allRows,
      query = com.example.util.LibraryReadingAnalyticsHelper.MovementTableQuery(searchQuery = "vasconcelos"),
      nowMs = nowMs
    )
    assertEquals(1, authorMatch.size)
    assertEquals("s1", authorMatch.first().studentId)

    // Öğrenci adına göre A->Z sıralama
    val sortedByStudentAsc = com.example.util.LibraryReadingAnalyticsHelper.applyFiltersAndSort(
      rows = allRows,
      query = com.example.util.LibraryReadingAnalyticsHelper.MovementTableQuery(
        sortColumn = com.example.util.LibraryReadingAnalyticsHelper.MovementSortColumn.STUDENT,
        sortAscending = true
      ),
      nowMs = nowMs
    )
    assertEquals(listOf("Ali Yılmaz", "Zeynep Kaya"), sortedByStudentAsc.map { it.studentName })

    // Bitiş tarihi sütunundan "Şu An Okunuyor" filtresi
    val activeOnly = com.example.util.LibraryReadingAnalyticsHelper.applyFiltersAndSort(
      rows = allRows,
      query = com.example.util.LibraryReadingAnalyticsHelper.MovementTableQuery(
        endDateFilter = com.example.util.LibraryReadingAnalyticsHelper.EndDateFilterMode.ACTIVE_ONLY
      ),
      nowMs = nowMs
    )
    assertEquals(1, activeOnly.size)
    assertTrue(activeOnly.first().isActive)
    assertEquals("s2", activeOnly.first().studentId)
  }

  @Test
  fun testLibraryDailyReadingPaceChartAndAnomalyDetection() {
    val cal = java.util.Calendar.getInstance()
    cal.set(2026, java.util.Calendar.DECEMBER, 5, 14, 0, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    val todayMs = cal.timeInMillis
    val threeDaysAgoMs = com.example.util.LibraryReadingAnalyticsHelper.addCalendarDays(todayMs, -3)

    val students = listOf(
      com.example.data.model.Student(id = "s_honest", studentNumber = "1", fullName = "Düzenli Okur", gender = "Kız"),
      com.example.data.model.Student(id = "s_spike", studentNumber = "2", fullName = "Hızlı Kayıt", gender = "Erkek")
    )

    // Düzenli Okur: 120 sayfa kitabı 4 günde (3 gün önce -> bugün) okudu = 30 syf/gün
    // Hızlı Kayıt: Aynı gün içinde 2 kitap (80 + 70 = 150 syf) bitirdi = 150 syf/gün (anomali!)
    val records = listOf(
      com.example.data.model.ReadingRecord(
        id = "r_honest",
        bookId = "b1",
        bookName = "Masallar",
        pageCount = 120,
        studentId = "s_honest",
        studentName = "Düzenli Okur",
        startDate = threeDaysAgoMs,
        endDate = todayMs,
        earnedStars = 10,
        createdAt = todayMs
      ),
      com.example.data.model.ReadingRecord(
        id = "r_spike_1",
        bookId = "b2",
        bookName = "Kitap A",
        pageCount = 80,
        studentId = "s_spike",
        studentName = "Hızlı Kayıt",
        startDate = todayMs,
        endDate = todayMs,
        earnedStars = 8,
        createdAt = todayMs
      ),
      com.example.data.model.ReadingRecord(
        id = "r_spike_2",
        bookId = "b3",
        bookName = "Kitap B",
        pageCount = 70,
        studentId = "s_spike",
        studentName = "Hızlı Kayıt",
        startDate = todayMs,
        endDate = todayMs,
        earnedStars = 7,
        createdAt = todayMs
      )
    )

    val honestSeries = com.example.util.LibraryReadingAnalyticsHelper.buildDailyReadingPaceSeries(
      records = records,
      selectedStudentId = "s_honest",
      totalDaysBack = 30,
      nowMs = todayMs
    )
    assertTrue(honestSeries.first().isToday)
    assertEquals(30, honestSeries[0].avgPagesPerDay)
    assertEquals(30, honestSeries[3].avgPagesPerDay)
    assertEquals(0, honestSeries[4].avgPagesPerDay)
    assertFalse(honestSeries[0].isAnomaly)

    val spikeSeries = com.example.util.LibraryReadingAnalyticsHelper.buildDailyReadingPaceSeries(
      records = records,
      selectedStudentId = "s_spike",
      totalDaysBack = 30,
      nowMs = todayMs
    )
    assertEquals(150, spikeSeries[0].avgPagesPerDay)
    assertTrue(spikeSeries[0].isAnomaly)

    val alerts = com.example.util.LibraryReadingAnalyticsHelper.findHighPaceStudents(
      records = records,
      students = students,
      lookbackDays = 30,
      nowMs = todayMs
    )
    assertEquals(1, alerts.size)
    assertEquals("s_spike", alerts.first().studentId)
    assertEquals(150, alerts.first().peakPagesPerDay)
  }

  @Test
  fun testLibraryRequestStatusScopedKeyPreventsScrollJump() {
    val pending = com.example.data.model.LibraryBookRequest(
      id = "req_1",
      classId = "cls_1",
      studentId = "st_1",
      studentName = "Ali",
      bookName = "Küçük Prens",
      pageCount = 100,
      status = com.example.data.model.LibraryRequestStatus.PENDING
    )
    val approved = pending.copy(status = com.example.data.model.LibraryRequestStatus.APPROVED)
    val rejected = pending.copy(status = com.example.data.model.LibraryRequestStatus.REJECTED)

    val pendingKey = com.example.ui.screens.libraryRequestListItemKey(pending)
    val approvedKey = com.example.ui.screens.libraryRequestListItemKey(approved)
    val rejectedKey = com.example.ui.screens.libraryRequestListItemKey(rejected)

    assertEquals("PENDING_req_1", pendingKey)
    assertEquals("APPROVED_req_1", approvedKey)
    assertEquals("REJECTED_req_1", rejectedKey)
    assertNotEquals(pendingKey, approvedKey)
    assertNotEquals(pendingKey, rejectedKey)
  }

  @Test
  fun testDailyQuizStartDateOptionsAndWrongAnswerBreakdown() {
    val helper = com.example.util.DailyQuizAnalyticsHelper
    val ahmet = com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "Ahmet", gender = "Erkek")
    val ali = com.example.data.model.Student(id = "s2", studentNumber = "102", fullName = "Ali", gender = "Erkek")
    val ayse = com.example.data.model.Student(id = "s3", studentNumber = "103", fullName = "Ayşe", gender = "Kız")

    val mcQuestion = com.example.data.model.DailyQuizQuestion(
      id = "q_mc",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "8 x 8 kaç eder?",
      options = listOf(
        com.example.data.model.DailyQuizOption("o1", "48"),
        com.example.data.model.DailyQuizOption("o2", "56"),
        com.example.data.model.DailyQuizOption("o3", "62"),
        com.example.data.model.DailyQuizOption("o4", "64")
      ),
      correctOptionId = "o4",
      categoryId = "matematik",
      starReward = 2
    )
    val tfQuestion = com.example.data.model.DailyQuizQuestion(
      id = "q_tf",
      type = com.example.data.model.DailyQuestionType.TRUE_FALSE,
      prompt = "Dünya Güneş etrafında döner.",
      options = listOf(
        com.example.data.model.DailyQuizOption("tf_true", "Doğru"),
        com.example.data.model.DailyQuizOption("tf_false", "Yanlış")
      ),
      correctOptionId = "tf_true",
      categoryId = "fen",
      starReward = 1
    )
    val shortQuestion = com.example.data.model.DailyQuizQuestion(
      id = "q_short",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      prompt = "Türkiye'nin başkenti neresidir?",
      correctTextAnswer = "Ankara",
      categoryId = "hayat_bilgisi",
      starReward = 2
    )

    val quizTodayA = com.example.data.model.DailyQuiz(
      id = "quiz_today_a",
      classId = "c1",
      title = "Matematik Paketi",
      publishDateKey = "2026-12-08",
      questions = listOf(mcQuestion, tfQuestion, shortQuestion)
    )
    val quizTodayB = quizTodayA.copy(id = "quiz_today_b", title = "Türkçe Paketi")
    val quizOlder = quizTodayA.copy(id = "quiz_older", publishDateKey = "2026-12-05")
    val quizNewest = quizTodayA.copy(id = "quiz_newest", publishDateKey = "2026-12-09")

    // 1. Başlangıç günü filtresi seçenekleri en yeniden eskiye sıralanmalı ve yalnızca paket olan günler gelmeli
    val dateOptions = helper.collectStartDateOptions(
      quizzes = listOf(quizOlder, quizTodayA, quizNewest, quizTodayB),
      todayKey = "2026-12-08"
    )
    assertEquals(listOf("2026-12-09", "2026-12-08", "2026-12-05"), dateOptions.map { it.dateKey })
    assertEquals(2, dateOptions.first { it.dateKey == "2026-12-08" }.quizCount)
    assertEquals("Bugün", dateOptions.first { it.dateKey == "2026-12-08" }.relativeBadge)
    assertEquals("Yarın", dateOptions.first { it.dateKey == "2026-12-09" }.relativeBadge)

    // 2. Soru bazlı doğruluk analizinde doğru cevap + yanlış yapan öğrenciler ve seçtikleri yanıtlar
    val subAhmet = helper.buildSubmissionAndStarPlan(
      quiz = quizTodayA,
      student = ahmet,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_mc", "matematik", selectedOptionId = "o3", isCorrect = false, earnedStars = 0),
        com.example.data.model.DailyQuestionAnswerRecord("q_tf", "fen", selectedOptionId = "tf_true", isCorrect = true, earnedStars = 1),
        com.example.data.model.DailyQuestionAnswerRecord("q_short", "hayat_bilgisi", typedAnswer = "İstanbul", isCorrect = false, earnedStars = 0)
      ),
      parentEmail = "veli1@example.com",
      parentName = "Veli 1",
      referenceDateKey = "2026-12-08"
    ).submission

    val subAli = helper.buildSubmissionAndStarPlan(
      quiz = quizTodayA,
      student = ali,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_mc", "matematik", selectedOptionId = "o2", isCorrect = false, earnedStars = 0),
        com.example.data.model.DailyQuestionAnswerRecord("q_tf", "fen", selectedOptionId = "tf_false", isCorrect = false, earnedStars = 0),
        com.example.data.model.DailyQuestionAnswerRecord("q_short", "hayat_bilgisi", typedAnswer = "", isCorrect = false, earnedStars = 0)
      ),
      parentEmail = "veli2@example.com",
      parentName = "Veli 2",
      referenceDateKey = "2026-12-08"
    ).submission

    val subAyse = helper.buildSubmissionAndStarPlan(
      quiz = quizTodayA,
      student = ayse,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_mc", "matematik", selectedOptionId = "o4", isCorrect = true, earnedStars = 2),
        com.example.data.model.DailyQuestionAnswerRecord("q_tf", "fen", selectedOptionId = "tf_true", isCorrect = true, earnedStars = 1),
        com.example.data.model.DailyQuestionAnswerRecord("q_short", "hayat_bilgisi", typedAnswer = "Ankara", isCorrect = true, earnedStars = 2)
      ),
      parentEmail = "veli3@example.com",
      parentName = "Veli 3",
      referenceDateKey = "2026-12-08"
    ).submission

    val report = helper.computeDailyQuizReport(
      quiz = quizTodayA,
      students = listOf(ali, ayse, ahmet),
      allSubmissions = listOf(subAli, subAyse, subAhmet)
    )

    val mcStat = report.questionStats[0]
    assertEquals("D", mcStat.correctAnswerLabel)
    assertEquals("64", mcStat.correctAnswerDetailText)
    assertEquals(2, mcStat.wrongCount)
    assertEquals(
      listOf("Ahmet (C)", "Ali (B)"),
      mcStat.wrongAnswerDetails.map { "${it.studentName} (${it.selectedAnswerLabel})" }
    )

    val tfStat = report.questionStats[1]
    assertEquals("Doğru", tfStat.correctAnswerLabel)
    assertEquals(
      listOf("Ali (Yanlış)"),
      tfStat.wrongAnswerDetails.map { "${it.studentName} (${it.selectedAnswerLabel})" }
    )

    val shortStat = report.questionStats[2]
    assertEquals("Ankara", shortStat.correctAnswerLabel)
    assertEquals(
      listOf("Ahmet (İstanbul)", "Ali (Boş)"),
      shortStat.wrongAnswerDetails.map { "${it.studentName} (${it.selectedAnswerLabel})" }
    )
    // "Boş" eşit sayıda son sırada yer almalı
    assertEquals(
      listOf("İstanbul (1)", "Boş (1)"),
      shortStat.wrongAnswerGroups.map { "${it.selectedAnswerLabel} (${it.count})" }
    )

    // 3. Çoklu öğrencili senaryoda gruplar en çok seçilenden aza sıralanmalı (örn. B (2), C (1))
    val zeynep = com.example.data.model.Student(id = "s4", studentNumber = "104", fullName = "Zeynep", gender = "Kız")
    val subZeynep = helper.buildSubmissionAndStarPlan(
      quiz = quizTodayA,
      student = zeynep,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_mc", "matematik", selectedOptionId = "o2", isCorrect = false, earnedStars = 0),
        com.example.data.model.DailyQuestionAnswerRecord("q_tf", "fen", selectedOptionId = "tf_true", isCorrect = true, earnedStars = 1),
        com.example.data.model.DailyQuestionAnswerRecord("q_short", "hayat_bilgisi", typedAnswer = "Ankara", isCorrect = true, earnedStars = 2)
      ),
      parentEmail = "veli4@example.com",
      parentName = "Veli 4",
      referenceDateKey = "2026-12-08"
    ).submission

    val groupedReport = helper.computeDailyQuizReport(
      quiz = quizTodayA,
      students = listOf(ali, ayse, ahmet, zeynep),
      allSubmissions = listOf(subAli, subAyse, subAhmet, subZeynep)
    )
    val groupedMc = groupedReport.questionStats[0]
    assertEquals(2, groupedMc.wrongAnswerGroups.size)
    assertEquals("B", groupedMc.wrongAnswerGroups[0].selectedAnswerLabel)
    assertEquals(2, groupedMc.wrongAnswerGroups[0].count)
    assertEquals("56", groupedMc.wrongAnswerGroups[0].optionDetailText)
    assertEquals(listOf("Ali", "Zeynep"), groupedMc.wrongAnswerGroups[0].students.map { it.studentName })
    assertEquals("C", groupedMc.wrongAnswerGroups[1].selectedAnswerLabel)
    assertEquals(1, groupedMc.wrongAnswerGroups[1].count)
    assertEquals("62", groupedMc.wrongAnswerGroups[1].optionDetailText)
    assertEquals(listOf("Ahmet"), groupedMc.wrongAnswerGroups[1].students.map { it.studentName })
  }

  @Test
  fun testStage1StarSummaryTotalsAndMaskedRankingMerge() {
    val records = listOf(
      com.example.data.model.StarRewardRecord(id = "r1", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1", categoryId = "mat", categoryName = "Matematik", starCount = 4, note = ""),
      com.example.data.model.StarRewardRecord(id = "r2", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1", categoryId = "mat", categoryName = "Matematik", starCount = 6, note = ""),
      com.example.data.model.StarRewardRecord(id = "r3", classId = "c1", studentId = "s2", studentName = "Ayşe", studentNumber = "2", categoryId = "turkce", categoryName = "Türkçe", starCount = 15, note = ""),
      com.example.data.model.StarRewardRecord(id = "r4", classId = "c1", studentId = "s3", studentName = "Mehmet", studentNumber = "3", categoryId = "fen", categoryName = "Fen", starCount = 8, note = ""),
      com.example.data.model.StarRewardRecord(id = "r5", classId = "c1", studentId = "", studentName = "", studentNumber = "", categoryId = "fen", categoryName = "Fen", starCount = 5, note = ""),
      com.example.data.model.StarRewardRecord(id = "r6", classId = "c1", studentId = "s3", studentName = "Mehmet", studentNumber = "3", categoryId = "fen", categoryName = "Fen", starCount = 0, note = "")
    )

    val totals = com.example.data.repository.StarRewardPersistenceHelper.buildStudentTotalsMap(records)
    assertEquals(mapOf("s1" to 10, "s2" to 15, "s3" to 8), totals)
    assertEquals(totals, com.example.data.repository.StarRewardPersistenceHelper.parseTotalsFromMap(mapOf("s1" to 10L, "s2" to "15", "s3" to 8)))

    val sig1 = com.example.data.repository.StarRewardPersistenceHelper.computeTotalsSignature(mapOf("s2" to 15, "s1" to 10, "s3" to 8))
    val sig2 = com.example.data.repository.StarRewardPersistenceHelper.computeTotalsSignature(mapOf("s1" to 10, "s3" to 8, "s2" to 15))
    assertEquals("Signature must be deterministic regardless of map order", sig1, sig2)

    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "Ali Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "Ayşe Demir", gender = "Kız"),
      com.example.data.model.Student(id = "s3", studentNumber = "3", fullName = "Mehmet Yılmaz", gender = "Erkek")
    )
    // Parent only holds detailed star records for their own child (s1), who just earned +7 live stars (total 17)
    val parentScopedStars = listOf(
      com.example.data.model.StarRewardRecord(id = "r1", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1", categoryId = "mat", categoryName = "Matematik", starCount = 10, note = ""),
      com.example.data.model.StarRewardRecord(id = "r7", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1", categoryId = "mat", categoryName = "Matematik", starCount = 7, note = "")
    )

    val ranking = com.example.util.ParentPrivacyHelper.buildMaskedClassStarRanking(
      allStudents = students,
      allClassStars = parentScopedStars,
      linkedStudentIds = setOf("s1"),
      activeStudentId = "s1",
      maxLimit = 10,
      studentTotalsOverride = totals
    )

    assertEquals(3, ranking.size)
    // Live linked child total (17) overrides summary (10) and takes rank 1
    assertEquals("s1", ranking[0].studentId)
    assertEquals(17, ranking[0].starCount)
    assertEquals("Ali Kaya (Çocuğunuz)", ranking[0].displayName)
    // Other classmates come from the 1-doc summary and remain KVKK-masked
    assertEquals("s2", ranking[1].studentId)
    assertEquals(15, ranking[1].starCount)
    assertEquals("Öğrenci", ranking[1].displayName)
    assertEquals("s3", ranking[2].studentId)
    assertEquals(8, ranking[2].starCount)
    assertEquals("Öğrenci", ranking[2].displayName)

    val helper = com.example.util.LibraryPersistenceHelper
    val books = listOf(
      com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Şeker Portakalı", author = "Vasconcelos", pageCount = 184, status = "Rafta"),
      com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Küçük Prens", author = "Saint-Exupéry", pageCount = 96, status = "Rafta")
    )
    assertEquals(
      "Catalog signature must be order-independent",
      helper.computeCatalogSummarySignature(books),
      helper.computeCatalogSummarySignature(books.reversed())
    )
    assertFalse("Oversized payload must be flagged by size guard", helper.isCatalogSummaryWithinLimit("x".repeat(helper.MAX_CATALOG_SUMMARY_BYTES + 10)))
  }

  @Test
  fun testStage2ClassActivityPulseSelectiveSyncAndKeepAlive() {
    val pulseHelper = com.example.util.ClassActivityPulseHelper
    val nowMs = 1_770_000_000_000L

    // 1. Legacy classroom (null or uninitialized pulse) must always fall back to fetching
    assertTrue(pulseHelper.hasAnyNewActivity(null, sinceMs = nowMs))
    assertTrue(
      pulseHelper.shouldFetchDomain(
        pulse = com.example.util.ClassActivityPulse(initialized = false, updatedAt = 0L),
        domain = com.example.util.ActivityPulseDomain.ANNOUNCEMENTS,
        sinceMs = nowMs
      )
    )

    // 2. First-ever background sync (sinceMs == 0) must fetch even when pulse exists
    val quietPulse = com.example.util.ClassActivityPulse(
      initialized = true,
      updatedAt = nowMs - 3_600_000L,
      domainTimestamps = mapOf(
        com.example.util.ActivityPulseDomain.ANNOUNCEMENTS to (nowMs - 3_600_000L),
        com.example.util.ActivityPulseDomain.STARS to (nowMs - 7_200_000L)
      )
    )
    assertTrue(pulseHelper.hasAnyNewActivity(quietPulse, sinceMs = 0L))

    // 3. Quiet slot: pulse updated 1h ago, device already synced 10m ago -> skip entire background scan
    val lastDeviceSyncMs = nowMs - 600_000L
    assertFalse(pulseHelper.hasAnyNewActivity(quietPulse, sinceMs = lastDeviceSyncMs))
    assertFalse(
      pulseHelper.shouldFetchDomain(
        pulse = quietPulse,
        domain = com.example.util.ActivityPulseDomain.ANNOUNCEMENTS,
        sinceMs = lastDeviceSyncMs
      )
    )

    // 4. Selective fetch: only MESSAGES changed 1 minute ago -> fetch MESSAGES, skip STARS/BOOKS/TOURNAMENTS
    val activePulse = com.example.util.ClassActivityPulse(
      initialized = true,
      updatedAt = nowMs - 60_000L,
      domainTimestamps = mapOf(
        com.example.util.ActivityPulseDomain.MESSAGES to (nowMs - 60_000L),
        com.example.util.ActivityPulseDomain.STARS to (nowMs - 3_600_000L)
      )
    )
    assertTrue(pulseHelper.hasAnyNewActivity(activePulse, sinceMs = lastDeviceSyncMs))
    assertTrue(
      pulseHelper.shouldFetchDomain(
        pulse = activePulse,
        domain = com.example.util.ActivityPulseDomain.MESSAGES,
        sinceMs = lastDeviceSyncMs
      )
    )
    assertFalse(
      pulseHelper.shouldFetchDomain(
        pulse = activePulse,
        domain = com.example.util.ActivityPulseDomain.STARS,
        sinceMs = lastDeviceSyncMs
      )
    )
    assertFalse(
      pulseHelper.shouldFetchDomain(
        pulse = activePulse,
        domain = com.example.util.ActivityPulseDomain.TOURNAMENTS,
        sinceMs = lastDeviceSyncMs
      )
    )

    // 5. Clock skew tolerance: activity within 5s before lastDeviceSyncMs still triggers fetch
    val skewPulse = com.example.util.ClassActivityPulse(
      initialized = true,
      updatedAt = lastDeviceSyncMs - 5_000L,
      domainTimestamps = mapOf(com.example.util.ActivityPulseDomain.BOOKS to (lastDeviceSyncMs - 5_000L))
    )
    assertTrue(pulseHelper.hasAnyNewActivity(skewPulse, sinceMs = lastDeviceSyncMs))
    assertTrue(
      pulseHelper.shouldFetchDomain(
        pulse = skewPulse,
        domain = com.example.util.ActivityPulseDomain.BOOKS,
        sinceMs = lastDeviceSyncMs
      )
    )

    // 6. Merge payload builder stamps initialized + updatedAt + requested domain fields
    val payload = pulseHelper.buildPulseMergePayload(
      domains = setOf(
        com.example.util.ActivityPulseDomain.ANNOUNCEMENTS,
        com.example.util.ActivityPulseDomain.LIBRARY_REQUESTS
      ),
      nowMs = nowMs
    )
    assertEquals(true, payload["initialized"])
    assertEquals(nowMs, payload["updatedAt"])
    assertEquals(nowMs, payload["announcementsAt"])
    assertEquals(nowMs, payload["libraryRequestsAt"])
    assertFalse(payload.containsKey("starsAt"))

    // 7. FirestoreListenerHub background grace keep-alive must be at least 3 minutes to avoid app-switch thrashing
    assertTrue(com.example.util.FirestoreListenerHub.BACKGROUND_IDLE_CLOSE_MS >= 3L * 60_000L)
  }

  @Test
  fun testStage3StudentRosterSummaryAndHomeSubmissionsCap() {
    val s1Offline = com.example.data.model.Student(
      id = "s1",
      studentNumber = "1",
      fullName = "Ali Kaya",
      gender = "Erkek",
      parentInviteCode = "AAA11111",
      parentEmail = "ali.veli@example.com",
      parentIsOnline = false,
      parentLastActiveMillis = 1_000L
    )
    val s1Online = s1Offline.copy(
      parentIsOnline = true,
      parentLastActiveMillis = 999_999L
    )
    val s2 = com.example.data.model.Student(
      id = "s2",
      studentNumber = "2",
      fullName = "Ayşe Demir",
      gender = "Kız",
      parentInviteCode = "BBB22222",
      parentEmail = "ayse.veli@example.com"
    )

    // 1. Roster signature must NOT change when parent presence/online status changes (prevents 30x fan-out writes)
    val sigOffline = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(listOf(s1Offline, s2))
    val sigOnline = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(listOf(s2, s1Online))
    assertEquals(sigOffline, sigOnline)

    // 2. Merging parent's real linked student with masked roster keeps real linked student & masks classmates
    val placeholders = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "Öğrenci", gender = "Erkek", parentInviteCode = ""),
      com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "Öğrenci", gender = "Kız", parentInviteCode = "")
    )
    val merged = com.example.data.repository.ClassRegistryRepository.mergeParentStudentsWithRoster(
      linkedStudents = listOf(s1Online),
      rosterPlaceholders = placeholders
    )
    assertEquals(2, merged.size)
    assertEquals("Ali Kaya", merged[0].fullName)
    assertEquals("ali.veli@example.com", merged[0].parentEmail)
    assertEquals("Öğrenci", merged[1].fullName)
    assertNull(merged[1].parentEmail)

    // 3. Home quiz submissions window stays lightweight (<= 80 docs vs 400 full history)
    assertTrue(com.example.util.DailyQuizPersistenceHelper.LIVE_HOME_SUBMISSIONS_WINDOW_LIMIT in 30L..80L)
  }

  @Test
  fun testParentBirthdayFriendNamesFallbackPreservesNamesWhilePrivacyHelperMasks() {
    val s1 = com.example.data.model.Student(
      id = "s1",
      studentNumber = "1",
      fullName = "Ali Kaya",
      gender = "Erkek",
      parentInviteCode = "AAA11111"
    )
    val s2 = com.example.data.model.Student(
      id = "s2",
      studentNumber = "2",
      fullName = "Ayşe Demir",
      gender = "Kız",
      parentInviteCode = "BBB22222"
    )

    // Existing parent APKs fall back to full student names when initializedByTeacher == false
    assertFalse(com.example.data.repository.ClassRegistryRepository.ROSTER_SUMMARY_INITIALIZED_BY_TEACHER)

    // When rosterPlaceholders is empty, fallback fullCollectionStudents is preserved across linked-student updates
    val base = com.example.data.repository.ClassRegistryRepository.selectParentRosterBase(
      rosterPlaceholders = emptyList(),
      fullCollectionStudents = listOf(s1, s2)
    )
    val merged = com.example.data.repository.ClassRegistryRepository.mergeParentStudentsWithRoster(
      linkedStudents = listOf(s1.copy(parentIsOnline = true)),
      rosterPlaceholders = base
    )
    assertEquals(2, merged.size)
    assertEquals("Ali Kaya", merged[0].fullName)
    assertEquals("Ayşe Demir", merged[1].fullName)

    // UI-level KVKK masking for star ranking still hides classmates as "Öğrenci"
    val maskedRanking = com.example.util.ParentPrivacyHelper.buildMaskedClassStarRanking(
      allStudents = merged,
      allClassStars = emptyList(),
      linkedStudentIds = setOf("s1"),
      activeStudentId = "s1",
      studentTotalsOverride = mapOf("s1" to 10, "s2" to 15)
    )
    assertEquals(2, maskedRanking.size)
    assertEquals("Öğrenci", maskedRanking.first { it.studentId == "s2" }.displayName)
    assertTrue(maskedRanking.first { it.studentId == "s1" }.displayName.contains("Ali Kaya"))
  }

  @Test
  fun testStage4AnnouncementReceiptMergeAndHubCloseIdleChannels() {
    val commHelper = com.example.util.CommunicationPersistenceHelper

    // 1. Receipt field keys are deterministic and safe for Firestore map fields (no dots/slashes)
    val key1 = commHelper.buildAnnouncementReceiptFieldKey("Ahmet Yılmaz (Veli.1)")
    val key2 = commHelper.buildAnnouncementReceiptFieldKey("Ahmet Yılmaz (Veli.1)")
    assertEquals(key1, key2)
    assertTrue(key1.startsWith("r_"))
    assertFalse(key1.contains("."))
    assertFalse(key1.contains("/"))

    // 2. Merging external announcement_receipts with legacy readReceipts deduplicates & preserves timestamps
    val announcements = listOf(
      com.example.data.model.Announcement(
        id = "ann_1",
        classId = "c1",
        title = "Veli Toplantısı",
        content = "Yarın saat 14:00",
        readReceipts = mapOf("Ayşe Demir" to 1_000L)
      ),
      com.example.data.model.Announcement(
        id = "ann_2",
        classId = "c1",
        title = "Gezi Duyurusu",
        content = "İzin belgesi",
        readReceipts = emptyMap()
      )
    )
    val externalReceipts = mapOf(
      "ann_1" to mapOf("Ayşe Demir" to 2_000L, "Mehmet Kaya" to 3_000L, "Zeynep Çelik" to 4_000L),
      "ann_2" to mapOf("Can Aksoy" to 5_000L)
    )
    val merged = commHelper.mergeAnnouncementReadReceipts(announcements, externalReceipts)
    assertEquals(setOf("Ayşe Demir", "Mehmet Kaya", "Zeynep Çelik"), merged[0].readReceipts.keys)
    assertEquals(3_000L, merged[0].readReceipts["Mehmet Kaya"])
    assertEquals(mapOf("Can Aksoy" to 5_000L), merged[1].readReceipts)

    // 2b. Edited announcement ignores stale receipts predating updatedAt, accepts newer post-edit reads
    val editedAnn = com.example.data.model.Announcement(
      id = "ann_edited",
      classId = "c1",
      title = "Güncel Saat",
      content = "Saat 15:00 oldu",
      updatedAt = 10_000L,
      isEdited = true,
      readReceipts = emptyMap()
    )
    val editedMerged = commHelper.mergeAnnouncementReadReceipts(
      listOf(editedAnn),
      mapOf("ann_edited" to mapOf("Eski Okuyan" to 5_000L, "Yeni Okuyan" to 12_000L))
    )
    assertFalse(editedMerged[0].readReceipts.containsKey("Eski Okuyan"))
    assertEquals(12_000L, editedMerged[0].readReceipts["Yeni Okuyan"])

    // 3. Parent Home quiz window stays compact (<= 5 quizzes)
    assertTrue(com.example.util.DailyQuizPersistenceHelper.LIVE_HOME_QUIZZES_WINDOW_LIMIT in 3L..5L)

    // 4. Hub full background hibernation closes even active screen-subscriber upstreams and resumes them on foreground
    val hub = com.example.util.FirestoreListenerHub
    hub.clearAll()
    hub.onAppForegroundChanged(true)
    var createCount = 0
    var closeCount = 0
    val received = mutableListOf<String>()
    val reg = hub.subscribe<String>(
      key = "stage4_hib_test:c1",
      createUpstream = { emit ->
        createCount++
        emit("v$createCount")
        com.google.firebase.firestore.ListenerRegistration { closeCount++ }
      },
      onUpdate = { received.add(it) },
      keepAliveMs = hub.DEFAULT_SCREEN_KEEP_ALIVE_MS
    )
    assertEquals(1, createCount)
    assertEquals(1, hub.openUpstreamCount())
    hub.onAppForegroundChanged(false)
    hub.hibernateAllUpstreamsForBackground()
    assertEquals(0, hub.openUpstreamCount())
    assertEquals(1, closeCount)
    assertEquals(1, hub.subscriberCount("stage4_hib_test:c1"))
    hub.onAppForegroundChanged(true)
    assertEquals(2, createCount)
    assertEquals(1, hub.openUpstreamCount())
    assertEquals(listOf("v1", "v2"), received)
    reg?.remove()
    hub.clearAll()
  }

  @Test
  fun testLibraryCurrentReadingStatusLatestBookAndDayPhrases() {
    val helper = com.example.ui.screens.LibraryCurrentReadingStatusHelper
    val dayMs = 86_400_000L
    val cal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 8, 12, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val now = cal.timeInMillis

    val students = listOf(
      com.example.data.model.Student(id = "s3", studentNumber = "102", fullName = "Can Aksoy", gender = "Erkek"),
      com.example.data.model.Student(id = "s1", studentNumber = "5", fullName = "Ali Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "12", fullName = "Ayşe Demir", gender = "Kız")
    )

    val books = listOf(
      com.example.data.model.Book(
        id = "b_old",
        registrationNo = 1,
        name = "Eski Aktif Kitap",
        pageCount = 64,
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment(studentId = "s1", studentName = "Ali Kaya", assignmentDate = now - 10 * dayMs)
        )
      ),
      com.example.data.model.Book(
        id = "b_latest",
        registrationNo = 2,
        name = "Küçük Prens",
        pageCount = 96,
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment(studentId = "s1", studentName = "Ali Kaya", assignmentDate = now - 3 * dayMs)
        )
      )
    )

    val records = listOf(
      com.example.data.model.ReadingRecord(
        id = "r_old",
        bookId = "b_a",
        bookName = "İlk Okunan Kitap",
        pageCount = 80,
        studentId = "s2",
        studentName = "Ayşe Demir",
        studentNumber = "12",
        startDate = now - 25 * dayMs,
        endDate = now - 20 * dayMs
      ),
      com.example.data.model.ReadingRecord(
        id = "r_latest",
        bookId = "b_b",
        bookName = "Şeker Portakalı",
        pageCount = 184,
        studentId = "s2",
        studentName = "Ayşe Demir",
        studentNumber = "12",
        startDate = now - 11 * dayMs,
        endDate = now - 5 * dayMs
      )
    )

    val rows = helper.buildStudentReadingStatuses(students, books, records, nowMillis = now)
    // Numeric studentNumber ordering: 5 -> 12 -> 102
    assertEquals(listOf("5", "12", "102"), rows.map { it.student.studentNumber })

    // Student #5 (Ali): READING latest active book ("Küçük Prens"), 3 days, 1 extra active book
    assertEquals(com.example.ui.screens.StudentCurrentReadingState.READING, rows[0].state)
    assertEquals("Okuyor", rows[0].statusBadgeLabel)
    assertEquals("Küçük Prens", rows[0].bookName)
    assertEquals(3, rows[0].elapsedDays)
    assertEquals("3 gündür okuyor", rows[0].durationPhrase)
    assertEquals(1, rows[0].extraActiveBooksCount)
    assertNull(rows[0].endDate)

    // Student #12 (Ayşe): FINISHED latest record ("Şeker Portakalı"), 5 days ago
    assertEquals(com.example.ui.screens.StudentCurrentReadingState.FINISHED, rows[1].state)
    assertEquals("Bitti", rows[1].statusBadgeLabel)
    assertEquals("Şeker Portakalı", rows[1].bookName)
    assertEquals(5, rows[1].elapsedDays)
    assertEquals("5 gün önce bitti", rows[1].durationPhrase)
    assertNotNull(rows[1].endDate)

    // Student #102 (Can): NO_RECORD
    assertEquals(com.example.ui.screens.StudentCurrentReadingState.NO_RECORD, rows[2].state)
    assertEquals("Kayıt Yok", rows[2].statusBadgeLabel)

    // Same-day phrases
    assertEquals("Bugün başladı", helper.formatDurationPhrase(com.example.ui.screens.StudentCurrentReadingState.READING, 0))
    assertEquals("Bugün bitti", helper.formatDurationPhrase(com.example.ui.screens.StudentCurrentReadingState.FINISHED, 0))
  }

  @Test
  fun testLibraryRequestMergeProtectsOutboxApprovalsAndTruncation() {
    val helper = com.example.util.LibraryRequestPersistenceHelper
    val pendingCloud = com.example.data.model.LibraryBookRequest(
      id = "req_1",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali Kaya",
      requestType = com.example.data.model.LibraryRequestType.FINISH_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      existingBookId = "b1",
      bookName = "Küçük Prens",
      createdAt = 10_000L
    )
    val teacherApprovedOutbox = pendingCloud.copy(
      status = com.example.data.model.LibraryRequestStatus.APPROVED,
      reviewedAt = 11_000L,
      reviewedByTeacherUid = "teacher_1"
    )
    val parentPendingOutbox = com.example.data.model.LibraryBookRequest(
      id = "req_parent_pending",
      classId = "c1",
      studentId = "s2",
      studentName = "Ayşe Demir",
      requestType = com.example.data.model.LibraryRequestType.START_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      bookName = "Şeker Portakalı",
      createdAt = 12_000L
    )
    val parentServerApproved = parentPendingOutbox.copy(
      status = com.example.data.model.LibraryRequestStatus.APPROVED,
      reviewedAt = 13_000L,
      reviewedByTeacherUid = "teacher_1"
    )
    val olderLocalApproved = com.example.data.model.LibraryBookRequest(
      id = "req_older",
      classId = "c1",
      studentId = "s3",
      studentName = "Can Aksoy",
      requestType = com.example.data.model.LibraryRequestType.START_BOOK,
      status = com.example.data.model.LibraryRequestStatus.APPROVED,
      bookName = "Pal Sokağı Çocukları",
      createdAt = 5_000L,
      reviewedAt = 6_000L
    )

    // 1. Stale server snapshot (PENDING) MUST NOT overwrite teacher's local APPROVED outbox decision
    val (mergedStaleServer, confirmedStale) = helper.mergeCloudRequestsWithLocalState(
      localRequests = listOf(teacherApprovedOutbox, olderLocalApproved),
      outboxRequests = listOf(teacherApprovedOutbox, parentPendingOutbox),
      cloudRequests = listOf(pendingCloud, parentServerApproved),
      queryLimit = 2,
      isFromCache = false
    )
    val req1AfterStale = mergedStaleServer.first { it.id == "req_1" }
    assertEquals(com.example.data.model.LibraryRequestStatus.APPROVED, req1AfterStale.status)
    assertFalse(confirmedStale.contains("req_1"))
    // Parent pending outbox accepts teacher's server decision and clears from outbox
    assertEquals(
      com.example.data.model.LibraryRequestStatus.APPROVED,
      mergedStaleServer.first { it.id == "req_parent_pending" }.status
    )
    assertTrue(confirmedStale.contains("req_parent_pending"))
    // Truncated snapshot (size == queryLimit) retains older local records
    assertTrue(mergedStaleServer.any { it.id == "req_older" })

    // 2. Cache snapshot matching APPROVED must keep outbox until real server confirms
    val (_, confirmedCacheOnly) = helper.mergeCloudRequestsWithLocalState(
      localRequests = listOf(teacherApprovedOutbox),
      outboxRequests = listOf(teacherApprovedOutbox),
      cloudRequests = listOf(teacherApprovedOutbox),
      queryLimit = 50,
      isFromCache = true
    )
    assertFalse(confirmedCacheOnly.contains("req_1"))

    // 3. Authoritative server snapshot matching APPROVED clears outbox entry
    val (_, confirmedServer) = helper.mergeCloudRequestsWithLocalState(
      localRequests = listOf(teacherApprovedOutbox),
      outboxRequests = listOf(teacherApprovedOutbox),
      cloudRequests = listOf(teacherApprovedOutbox),
      queryLimit = 50,
      isFromCache = false
    )
    assertTrue(confirmedServer.contains("req_1"))
  }

  @Test
  fun testLibraryRequestSettleDuplicatePendingSiblings() {
    val helper = com.example.util.LibraryRequestPersistenceHelper
    val primary = com.example.data.model.LibraryBookRequest(
      id = "r_primary",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali Kaya",
      requestType = com.example.data.model.LibraryRequestType.START_BOOK,
      status = com.example.data.model.LibraryRequestStatus.PENDING,
      bookName = "Küçük Prens",
      createdAt = 20_000L
    )
    val duplicateDifferentCase = primary.copy(
      id = "r_dup",
      bookName = "  KÜÇÜK PRENS ",
      createdAt = 19_000L
    )
    val differentTypeSameBook = primary.copy(
      id = "r_finish",
      requestType = com.example.data.model.LibraryRequestType.FINISH_BOOK,
      createdAt = 18_000L
    )
    val differentStudent = primary.copy(
      id = "r_other_student",
      studentId = "s2",
      studentName = "Ayşe Demir",
      createdAt = 17_000L
    )

    val resolvedPrimary = primary.copy(
      status = com.example.data.model.LibraryRequestStatus.APPROVED,
      existingBookId = "book_99",
      reviewedAt = 25_000L,
      reviewedByTeacherUid = "t1"
    )

    val (updated, settledSiblings) = helper.settleDuplicatePendingSiblings(
      allRequests = listOf(primary, duplicateDifferentCase, differentTypeSameBook, differentStudent),
      resolvedRequest = resolvedPrimary
    )

    assertEquals(1, settledSiblings.size)
    assertEquals("r_dup", settledSiblings.first().id)
    assertEquals(com.example.data.model.LibraryRequestStatus.APPROVED, settledSiblings.first().status)
    assertEquals("book_99", settledSiblings.first().existingBookId)

    assertEquals(
      com.example.data.model.LibraryRequestStatus.APPROVED,
      updated.first { it.id == "r_dup" }.status
    )
    assertEquals(
      com.example.data.model.LibraryRequestStatus.PENDING,
      updated.first { it.id == "r_finish" }.status
    )
    assertEquals(
      com.example.data.model.LibraryRequestStatus.PENDING,
      updated.first { it.id == "r_other_student" }.status
    )
  }

  @Test
  fun testFirestoreQuotaGuardPacificResetDayClearsCooldowns() {
    val guard = com.example.util.FirestoreQuotaGuard
    guard.reset()
    try {
      val laTz = java.util.TimeZone.getTimeZone("America/Los_Angeles")
      val beforeMidnightCal = java.util.Calendar.getInstance(laTz).apply {
        set(2026, java.util.Calendar.DECEMBER, 8, 23, 55, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }
      val hitMs = beforeMidnightCal.timeInMillis
      val stillSameDayMs = hitMs + 60_000L // 23:56 LA
      val afterMidnightMs = hitMs + 10 * 60_000L // 00:05 Dec 9 LA

      assertEquals("2026-12-08", guard.quotaResetDayKey(hitMs))
      assertEquals("2026-12-09", guard.quotaResetDayKey(afterMidnightMs))
      assertFalse(guard.hasQuotaResetDayChanged(hitMs, stillSameDayMs))
      assertTrue(guard.hasQuotaResetDayChanged(hitMs, afterMidnightMs))

      guard.recordQuotaExceeded(source = "unit_test", nowMs = hitMs)
      assertTrue(guard.isForegroundCoolingDown(stillSameDayMs))
      assertTrue(guard.isBackgroundCoolingDown(stillSameDayMs))

      // Immediately after Pacific midnight reset, cooldowns lift even though < 2 min / 60 min elapsed
      assertFalse(guard.isForegroundCoolingDown(afterMidnightMs))
      assertFalse(guard.isBackgroundCoolingDown(afterMidnightMs))
    } finally {
      guard.reset()
    }
  }

  @Test
  fun testFirestoreListenerHubErroredChannelRecovery() {
    val hub = com.example.util.FirestoreListenerHub
    val guard = com.example.util.FirestoreQuotaGuard
    hub.clearAll()
    guard.reset()
    try {
      hub.onAppForegroundChanged(true)
      var createCalls = 0
      var removedCalls = 0
      val updates = mutableListOf<String>()

      val reg = hub.subscribe<String>(
        key = "lib_requests:c_recover",
        createUpstream = { emit ->
          createCalls++
          emit("batch_$createCalls")
          com.google.firebase.firestore.ListenerRegistration { removedCalls++ }
        },
        onUpdate = { updates.add(it) }
      )
      assertNotNull(reg)
      assertEquals(1, createCalls)
      assertEquals(1, hub.openUpstreamCount())

      // Simulate upstream listener failing with quota error
      hub.reportUpstreamError(
        key = "lib_requests:c_recover",
        error = RuntimeException("RESOURCE_EXHAUSTED: Quota exceeded"),
        nowMs = System.currentTimeMillis()
      )
      assertEquals(1, removedCalls)
      assertEquals(0, hub.openUpstreamCount())
      assertTrue(hub.hasErroredUpstream("lib_requests:c_recover"))

      // Force retry (or after quota reset) recreates upstream without orphan listeners
      val resumed = hub.retryErroredChannels(keyPrefix = "lib_requests:", force = true)
      assertEquals(1, resumed)
      assertEquals(2, createCalls)
      assertEquals(1, hub.openUpstreamCount())
      assertFalse(hub.hasErroredUpstream("lib_requests:c_recover"))
      assertEquals(listOf("batch_1", "batch_2"), updates)

      reg?.remove()
    } finally {
      hub.clearAll()
      guard.reset()
    }
  }

  @Test
  fun testBackgroundQuietPulseRecoveryBypass() {
    val helper = com.example.util.BackgroundNotificationSyncHelper
    assertTrue(
      helper.shouldSkipQuietPulseForRecovery(
        hasAnyNewActivity = false,
        needsLibraryRecovery = false
      )
    )
    assertFalse(
      helper.shouldSkipQuietPulseForRecovery(
        hasAnyNewActivity = false,
        needsLibraryRecovery = true
      )
    )
    assertFalse(
      helper.shouldSkipQuietPulseForRecovery(
        hasAnyNewActivity = false,
        needsLibraryRecovery = false,
        needsStarsRecovery = true
      )
    )
  }

  @Test
  fun testNotificationReadStateCompactionPreservesSuppressionUnderSmallCaps() {
    val t1 = 1_700_000_000_000L
    val t2 = t1 + 120_000L
    val manyReadIds = (1..250).map { "notif_item_$it" }.toSet() + setOf("app_update_450")
    val manySeenKeys = (1..300).map { "seen_key_$it" }.toSet()
    val manyMsgIds = (1..250).map { "msg_id_$it" }.toSet()

    val bloated = com.example.util.NotificationReadSyncState(
      readAllBeforeMs = t1,
      baselineMs = t1,
      readNotificationIds = manyReadIds,
      seenEventKeys = manySeenKeys,
      dismissedMessageIds = manyMsgIds
    )
    val compacted = com.example.util.NotificationLifecycleHelper.compactForCloudStorage(bloated)
    assertTrue(compacted.readNotificationIds.size <= com.example.util.NotificationLifecycleHelper.MAX_SYNCED_READ_IDS)
    assertTrue(compacted.seenEventKeys.size <= com.example.util.NotificationLifecycleHelper.MAX_SYNCED_SEEN_KEYS)
    assertTrue(compacted.dismissedMessageIds.size <= com.example.util.NotificationLifecycleHelper.MAX_SYNCED_MESSAGE_IDS)
    // App update dismissal IDs must never be evicted by compaction
    assertTrue("app_update_450" in compacted.readNotificationIds)

    val oldNotif = com.example.data.model.BirizNotification(
      id = "notif_old_55",
      title = "Duyuru",
      message = "Eski duyuru",
      timestamp = t1 + 10_000L,
      type = com.example.data.model.NotificationType.ANNOUNCEMENT,
      targetSubPageName = "ANNOUNCEMENTS"
    )
    val updateNotif = com.example.data.model.BirizNotification(
      id = "app_update_500",
      title = "Yeni Sürüm",
      message = "v5",
      timestamp = t1,
      type = com.example.data.model.NotificationType.APP_UPDATE,
      targetSubPageName = "APP_UPDATE"
    )
    val afterAllRead = com.example.util.NotificationLifecycleHelper.recordAllNotificationsRead(
      state = compacted,
      currentNotifications = listOf(oldNotif, updateNotif),
      currentUnreadMessageIds = listOf("m1", "m2"),
      currentSeenEventKeys = setOf("custom_event_1"),
      nowMillis = t2
    )
    // Timestamp-covered regular notification IDs are pruned because readAllBeforeMs covers them
    assertFalse(oldNotif.id in afterAllRead.readNotificationIds)
    assertTrue(updateNotif.id in afterAllRead.readNotificationIds)
    assertTrue("app_update_450" in afterAllRead.readNotificationIds)
    assertTrue(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(oldNotif, afterAllRead))
    assertTrue(com.example.util.NotificationLifecycleHelper.isNotificationDismissed(updateNotif, afterAllRead))
  }

  @Test
  fun testBackgroundSyncDeltaCutoffAndPushAwareSlotPolicy() {
    val helper = com.example.util.BackgroundNotificationSyncHelper
    val nowMs = 1_760_000_000_000L
    // First-time sync (no cursor) must return 0L so initial bounded query runs
    assertEquals(0L, helper.computeDeltaQueryCutoffMs(pulseCursorMs = 0L, nowMs = nowMs))
    // Active cursor subtracts 2-minute clock skew tolerance
    val cursor = nowMs - 30L * 60_000L
    assertEquals(cursor - 2L * 60_000L, helper.computeDeltaQueryCutoffMs(pulseCursorMs = cursor, nowMs = nowMs))

    // Push active: skip 12 and 16, keep 20 evening safety sweep
    assertFalse(helper.shouldRunSlotWithActivePush("2026-12-09_12", isPushActive = true, needsAnyRecovery = false))
    assertFalse(helper.shouldRunSlotWithActivePush("2026-12-09_16", isPushActive = true, needsAnyRecovery = false))
    assertTrue(helper.shouldRunSlotWithActivePush("2026-12-09_20", isPushActive = true, needsAnyRecovery = false))

    // Recovery pending: ALWAYS run even when push is active
    assertTrue(helper.shouldRunSlotWithActivePush("2026-12-09_12", isPushActive = true, needsAnyRecovery = true))

    // Push inactive: run all 3 slots normally
    assertTrue(helper.shouldRunSlotWithActivePush("2026-12-09_12", isPushActive = false, needsAnyRecovery = false))
    assertTrue(helper.shouldRunSlotWithActivePush("2026-12-09_16", isPushActive = false, needsAnyRecovery = false))
  }

  @Test
  fun testFirestoreQuotaGuardRestErrorDetection() {
    val guard = com.example.util.FirestoreQuotaGuard
    assertTrue(guard.isQuotaRestError(429, null))
    assertTrue(guard.isQuotaRestError(403, """{"error":{"status":"RESOURCE_EXHAUSTED","message":"Quota exceeded."}}"""))
    assertTrue(guard.isQuotaRestError(400, "Daily usage limits reached"))
    assertFalse(guard.isQuotaRestError(403, "PERMISSION_DENIED"))
    assertFalse(guard.isQuotaRestError(404, "NOT_FOUND"))
  }

  @Test
  fun testStarRewardOutboxMergeProtectsOfflineAndQuotaAwards() {
    val helper = com.example.data.repository.StarRewardPersistenceHelper
    val existingServer = com.example.data.model.StarRewardRecord(
      id = "star_1",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "cat_1",
      categoryName = "Ödev",
      starCount = 2,
      note = "",
      timestamp = 1_000L
    )
    val pendingOffline = existingServer.copy(id = "star_2", starCount = 3, timestamp = 2_000L)

    // 1. Stale server snapshot without star_2 must NOT erase pending outbox record star_2
    val (mergedBeforeConfirm, confirmedBefore) = helper.mergeCloudStarsWithOutbox(
      localRecords = listOf(pendingOffline, existingServer),
      outboxRecords = listOf(pendingOffline),
      cloudRecords = listOf(existingServer),
      isFromCache = false,
      scopedStudentIds = setOf("s1")
    )
    assertEquals(listOf("star_2", "star_1"), mergedBeforeConfirm.map { it.id })
    assertEquals(5, helper.getStudentTotalStars(mergedBeforeConfirm, "s1"))
    assertTrue(confirmedBefore.isEmpty())

    // 2. Empty cache snapshot during offline reconnect must preserve local + outbox records
    val (mergedEmptyCache, confirmedEmptyCache) = helper.mergeCloudStarsWithOutbox(
      localRecords = listOf(pendingOffline, existingServer),
      outboxRecords = listOf(pendingOffline),
      cloudRecords = emptyList(),
      isFromCache = true,
      scopedStudentIds = setOf("s1")
    )
    assertEquals(5, helper.getStudentTotalStars(mergedEmptyCache, "s1"))
    assertTrue(confirmedEmptyCache.isEmpty())

    // 3. Once server confirms star_2, outbox confirmation returns star_2 for cleanup
    val (mergedAfterConfirm, confirmedAfter) = helper.mergeCloudStarsWithOutbox(
      localRecords = listOf(pendingOffline, existingServer),
      outboxRecords = listOf(pendingOffline),
      cloudRecords = listOf(pendingOffline, existingServer),
      isFromCache = false,
      scopedStudentIds = setOf("s1")
    )
    assertEquals(5, helper.getStudentTotalStars(mergedAfterConfirm, "s1"))
    assertEquals(setOf("star_2"), confirmedAfter)
  }

  @Test
  fun testFirestoreListenerHubBackgroundIdleDelayIs15Minutes() {
    assertEquals(15L * 60_000L, com.example.util.FirestoreListenerHub.BACKGROUND_IDLE_CLOSE_MS)
  }

  @Test
  fun testMissingCollectionGroupIndexGuardDetectionAndBackoff() {
    val guard = com.example.util.FirestoreQuotaGuard
    guard.reset()

    // Error detection (SDK message + REST 400 FAILED_PRECONDITION)
    assertTrue(guard.isMissingIndexError(IllegalStateException("FAILED_PRECONDITION: The query requires an index.")))
    assertTrue(guard.isMissingIndexError(RuntimeException("No matching index found for collection group students")))
    assertFalse(guard.isMissingIndexError(IllegalStateException("PERMISSION_DENIED")))

    assertTrue(guard.isMissingIndexRestError(400, """{"error":{"status":"FAILED_PRECONDITION","message":"The query requires an index."}}"""))
    assertFalse(guard.isMissingIndexRestError(429, "RESOURCE_EXHAUSTED"))
    assertFalse(guard.isMissingIndexRestError(404, "NOT_FOUND"))

    // 12h backoff per scope
    val t0 = 1_700_000_000_000L
    assertFalse(guard.shouldSkipCollectionGroupQuery(null, "students_parentEmail", nowMs = t0))
    guard.recordMissingCollectionGroupIndex(null, "students_parentEmail", nowMs = t0)

    assertTrue(guard.shouldSkipCollectionGroupQuery(null, "students_parentEmail", nowMs = t0 + 60_000L))
    assertFalse("Different scope must remain unaffected", guard.shouldSkipCollectionGroupQuery(null, "students_parentCode", nowMs = t0 + 60_000L))
    assertFalse(
      "Backoff must expire after 12 hours so newly created indexes take effect",
      guard.shouldSkipCollectionGroupQuery(null, "students_parentEmail", nowMs = t0 + guard.MISSING_INDEX_BACKOFF_MS + 1L)
    )
    guard.reset()
  }

  @Test
  fun testTeacherMetaBootstrap24HourThrottle() {
    val t0 = 1_700_000_000_000L
    val pulse = com.example.util.ClassActivityPulseHelper
    assertTrue(pulse.shouldRunTeacherBootstrap(0L, nowMs = t0))
    assertFalse(pulse.shouldRunTeacherBootstrap(t0, nowMs = t0 + 60_000L))
    assertTrue(pulse.shouldRunTeacherBootstrap(t0, nowMs = t0 + pulse.TEACHER_BOOTSTRAP_TTL_MS))

    val stars = com.example.data.repository.StarRewardPersistenceHelper
    assertTrue(stars.shouldRunStarsSummaryBootstrap(0L, nowMs = t0))
    assertFalse(stars.shouldRunStarsSummaryBootstrap(t0, nowMs = t0 + 60_000L))
    assertTrue(stars.shouldRunStarsSummaryBootstrap(t0, nowMs = t0 + stars.SUMMARY_BOOTSTRAP_TTL_MS))
  }

  @Test
  fun testStudentStarSummaryBuildCategoriesTop5AndWeekMonthRollover() {
    val helper = com.example.data.repository.StarRewardPersistenceHelper
    // Fixed anchor: Wednesday 2026-04-15 12:00 UTC
    val cal = java.util.Calendar.getInstance(java.util.Locale("tr", "TR")).apply {
      set(2026, java.util.Calendar.APRIL, 15, 12, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val nowMs = cal.timeInMillis
    val dayMs = 24L * 60L * 60_000L

    val records = listOf(
      com.example.data.model.StarRewardRecord(
        id = "r1", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "mat", categoryName = "Matematik",
        starCount = 2, note = "Çarpma işlemi", timestamp = nowMs - 1_000L
      ),
      com.example.data.model.StarRewardRecord(
        id = "r2", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "kitap", categoryName = "Kitap Kurdu",
        starCount = 3, note = "Haftalık kitap", timestamp = nowMs - dayMs
      ),
      com.example.data.model.StarRewardRecord(
        id = "r3", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "mat", categoryName = "Matematik",
        starCount = 4, note = "Problem çözme", timestamp = nowMs - 8 * dayMs // same month, prev week
      ),
      com.example.data.model.StarRewardRecord(
        id = "r4", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "davranis", categoryName = "Örnek Davranış",
        starCount = 1, note = "Arkadaşına yardım", timestamp = nowMs - 10 * dayMs // same month, prev week
      ),
      com.example.data.model.StarRewardRecord(
        id = "r5", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "kitap", categoryName = "Kitap Kurdu",
        starCount = 2, note = "Mart okuması", timestamp = nowMs - 25 * dayMs // March (prev month)
      ),
      com.example.data.model.StarRewardRecord(
        id = "r6", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "turkce", categoryName = "Türkçe",
        starCount = 1, note = "Şubat ödevi", timestamp = nowMs - 50 * dayMs // Feb (6th oldest)
      ),
      // Duplicate id must be ignored
      com.example.data.model.StarRewardRecord(
        id = "r1", classId = "c1", studentId = "s1", studentName = "Ali", studentNumber = "1",
        categoryId = "mat", categoryName = "Matematik",
        starCount = 99, note = "Duplicate", timestamp = nowMs
      ),
      // Another student's record must be excluded
      com.example.data.model.StarRewardRecord(
        id = "other", classId = "c1", studentId = "s2", studentName = "Ayşe", studentNumber = "2",
        categoryId = "mat", categoryName = "Matematik",
        starCount = 10, note = "Diğer öğrenci", timestamp = nowMs
      )
    )

    val summary = helper.buildStudentStarSummary(
      classId = "c1",
      studentId = "s1",
      recordsForStudent = records,
      nowMs = nowMs
    )

    assertEquals("s1", summary.studentId)
    assertEquals(13, summary.totalStars)
    assertEquals(6, summary.totalRecords)
    assertEquals(5, summary.recentStars.size)
    assertEquals(listOf("r1", "r2", "r3", "r4", "r5"), summary.recentStars.map { it.id })
    // Category totals sorted descending by star count: Matematik(6), Kitap Kurdu(5), Türkçe(1), Örnek Davranış(1)
    assertEquals(6, summary.categoryTotals["Matematik"])
    assertEquals(5, summary.categoryTotals["Kitap Kurdu"])
    assertEquals(1, summary.categoryTotals["Örnek Davranış"])
    assertEquals(1, summary.categoryTotals["Türkçe"])
    assertEquals("Matematik", summary.categoryTotals.keys.first())

    // Same week: r1 (2) + r2 (3) = 5; Same month (April): r1(2) + r2(3) + r3(4) + r4(1) = 10
    assertEquals(5, helper.effectiveThisWeekStars(summary, nowMs))
    assertEquals(10, helper.effectiveThisMonthStars(summary, nowMs))

    // Next week (still April): this week resets to 0, this month stays 10
    val nextWeekMs = nowMs + 7 * dayMs
    assertEquals(0, helper.effectiveThisWeekStars(summary, nextWeekMs))
    assertEquals(10, helper.effectiveThisMonthStars(summary, nextWeekMs))

    // Next month (May): both week and month reset to 0
    val nextMonthMs = nowMs + 25 * dayMs
    assertEquals(0, helper.effectiveThisWeekStars(summary, nextMonthMs))
    assertEquals(0, helper.effectiveThisMonthStars(summary, nextMonthMs))
  }

  @Test
  fun testStudentStarSummaryIdempotentDeltaAndSignature() {
    val helper = com.example.data.repository.StarRewardPersistenceHelper
    val cal = java.util.Calendar.getInstance(java.util.Locale("tr", "TR")).apply {
      set(2026, java.util.Calendar.APRIL, 15, 12, 0, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val nowMs = cal.timeInMillis

    val initialRecords = (1..5).map { idx ->
      com.example.data.model.StarRewardRecord(
        id = "base_$idx",
        classId = "c1",
        studentId = "s1",
        studentName = "Ali",
        studentNumber = "1",
        categoryId = "mat",
        categoryName = "Matematik",
        starCount = 1,
        note = "Görev $idx",
        timestamp = nowMs - idx * 60_000L
      )
    }
    val baseSummary = helper.buildStudentStarSummary("c1", "s1", initialRecords, nowMs)
    val baseSig = helper.computeStudentSummarySignature(baseSummary)

    val quizReward = com.example.data.model.StarRewardRecord(
      id = "quiz_2026_04_15",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "daily_quiz",
      categoryName = "Günün Soruları",
      starCount = 3,
      note = "Günün Soruları ödülü",
      timestamp = nowMs + 10_000L
    )

    val updated = helper.applyIdempotentStarDeltaToSummary(baseSummary, listOf(quizReward), nowMs + 10_000L)
    assertEquals(8, updated.totalStars)
    assertEquals(6, updated.totalRecords)
    assertEquals(3, updated.categoryTotals["Günün Soruları"])
    assertEquals(5, updated.categoryTotals["Matematik"])
    assertEquals(5, updated.recentStars.size)
    assertEquals("quiz_2026_04_15", updated.recentStars.first().id)
    assertEquals(8, updated.thisWeekStars)
    assertEquals(8, updated.thisMonthStars)
    assertFalse(baseSig == helper.computeStudentSummarySignature(updated))

    // Applying the exact same quiz reward again must be a no-op (idempotent)
    val retried = helper.applyIdempotentStarDeltaToSummary(updated, listOf(quizReward), nowMs + 20_000L)
    assertEquals(8, retried.totalStars)
    assertEquals(6, retried.totalRecords)
    assertEquals(3, retried.categoryTotals["Günün Soruları"])
  }

  @Test
  fun testChatMessage24HourAutoExpiryAndScheduledProtection() {
    val now = 1_750_000_000_000L
    val hourMs = 60L * 60_000L
    val freshMsg = com.example.data.model.ChatMessage(
      id = "m_fresh", classId = "c1", studentId = "s1", studentNumber = "1",
      studentName = "Ali", parentName = "Veli", parentEmail = "veli@example.com",
      isFromTeacher = true, senderName = "Öğretmen", text = "Merhaba",
      timestamp = now - 23 * hourMs
    )
    val expiredMsg = freshMsg.copy(
      id = "m_expired",
      timestamp = now - 25 * hourMs
    )
    val scheduledFutureMsg = freshMsg.copy(
      id = "m_sched_future",
      timestamp = now - 30 * hourMs, // created 30h ago
      scheduledFor = now + 2 * hourMs // scheduled for 2h in the future -> must NOT expire yet!
    )
    val scheduledDeliveredRecently = freshMsg.copy(
      id = "m_sched_recent",
      timestamp = now - 30 * hourMs,
      scheduledFor = now - 2 * hourMs // delivered 2h ago -> 24h clock starts from scheduledFor
    )

    assertFalse(freshMsg.isExpired24h(now))
    assertTrue(expiredMsg.isExpired24h(now))
    assertFalse(scheduledFutureMsg.isExpired24h(now))
    assertFalse(scheduledDeliveredRecently.isExpired24h(now))

    val filtered = com.example.util.ChatVisibilityHelper.filterVisibleMessages(
      messages = listOf(freshMsg, expiredMsg, scheduledFutureMsg, scheduledDeliveredRecently),
      viewerIsTeacher = true,
      viewerIsParent = false,
      currentParentEmail = "ogretmen@example.com",
      clearTimestamps = emptyMap(),
      nowMillis = now,
      enforceRetention24h = true
    )
    assertEquals(listOf("m_fresh", "m_sched_future", "m_sched_recent"), filtered.map { it.id })

    // Parent window limit & 6h teacher expired-cleanup throttle
    assertEquals(15L, com.example.util.CommunicationPersistenceHelper.LIVE_PARENT_CHAT_WINDOW_LIMIT)
    assertTrue(com.example.util.CommunicationPersistenceHelper.shouldRunExpiredChatCleanup(0L, now))
    assertFalse(com.example.util.CommunicationPersistenceHelper.shouldRunExpiredChatCleanup(now - hourMs, now))
    assertTrue(
      com.example.util.CommunicationPersistenceHelper.shouldRunExpiredChatCleanup(
        now - com.example.util.CommunicationPersistenceHelper.EXPIRED_CHAT_CLEANUP_INTERVAL_MS,
        now
      )
    )
  }

  @Test
  fun testTeacherClearedSystemNoticeVisibilityAndNoUnreadNotification() {
    val now = 1_750_000_000_000L
    val student = com.example.data.model.Student(
      id = "s1",
      studentNumber = "1",
      fullName = "ALİ YILMAZ",
      gender = "ERKEK",
      parentName = "Ayşe Yılmaz",
      parentEmail = "ayse@example.com"
    )
    val notice = com.example.util.CommunicationPersistenceHelper.buildTeacherClearedSystemMessage(
      classId = "c1",
      student = student,
      teacherName = "Cihan Öğretmen",
      nowMs = now
    )

    assertTrue(notice.isTeacherClearedNotice())
    assertEquals("sys_cleared_s1", notice.id)
    assertEquals(com.example.data.model.MessageStatus.READ, notice.status)
    assertFalse(notice.isExpired24h(now + 60_000L))
    assertTrue(notice.isExpired24h(now + com.example.data.model.ChatMessage.CHAT_RETENTION_MS + 1L))

    // Must be visible to parent inside the chat thread
    assertTrue(
      com.example.util.ChatVisibilityHelper.isMessageVisibleToViewer(
        msg = notice,
        viewerIsTeacher = false,
        viewerIsParent = true,
        currentParentEmail = "ayse@example.com",
        clearTimestamps = emptyMap(),
        nowMillis = now + 1_000L,
        linkedParentStudentIds = listOf("s1"),
        enforceRetention24h = true
      )
    )

    // Must NEVER trigger an incoming unread badge or push notification for the parent
    assertFalse(
      com.example.util.NotificationLifecycleHelper.isIncomingMessageForViewer(
        msg = notice,
        viewerIsTeacher = false,
        viewerIsParent = true,
        linkedParentStudentIds = listOf("s1"),
        currentUserEmail = "ayse@example.com",
        nowMillis = now + 1_000L
      )
    )
  }

  @Test
  fun testLiveAnnouncementsCapOf5AndOlderMergePrecedence() {
    val helper = com.example.util.CommunicationPersistenceHelper
    assertEquals(5L, helper.LIVE_ANNOUNCEMENTS_WINDOW_LIMIT)
    assertEquals(5L, helper.OLDER_ANNOUNCEMENTS_PAGE_SIZE)

    val liveNew = com.example.data.model.Announcement(
      id = "a6", classId = "c1", title = "Yeni Duyuru", content = "Güncel", createdAt = 6_000L
    )
    val liveUpdated = com.example.data.model.Announcement(
      id = "a5", classId = "c1", title = "Güncellenmiş #5", content = "Canlı", createdAt = 5_000L
    )
    val olderStaleCopy = com.example.data.model.Announcement(
      id = "a5", classId = "c1", title = "Eski Kopya #5", content = "Eski", createdAt = 5_000L
    )
    val olderPageItem = com.example.data.model.Announcement(
      id = "a4", classId = "c1", title = "Duyuru #4", content = "Arşiv", createdAt = 4_000L
    )
    val deletedOldItem = com.example.data.model.Announcement(
      id = "a3", classId = "c1", title = "Silinmiş #3", content = "Silindi", createdAt = 3_000L
    )

    val merged = helper.mergeLiveAndOlderAnnouncements(
      liveAnnouncements = listOf(liveUpdated, liveNew),
      olderAnnouncements = listOf(olderStaleCopy, olderPageItem, deletedOldItem),
      deletedIds = setOf("a3")
    )

    assertEquals(listOf("a6", "a5", "a4"), merged.map { it.id })
    assertEquals("Güncellenmiş #5", merged.first { it.id == "a5" }.title)
  }

  @Test
  fun testStudentReadingSummaryTop5TotalsInventoryAndRepeatReads() {
    val libHelper = com.example.util.LibraryPersistenceHelper
    assertEquals(5, libHelper.MAX_RECENT_PARENT_READING_RECORDS)

    // 8 finished books for student s1 (including a repeat read of book_1 with 0 stars) + 1 record for another student s2
    val records = listOf(
      com.example.data.model.ReadingRecord("r1", "b1", "Küçük Prens", 100, "s1", "Ali", "1", 1000L, 2000L, 2, createdAt = 2000L),
      com.example.data.model.ReadingRecord("r2", "b1", "Küçük Prens", 100, "s1", "Ali", "1", 2100L, 3000L, 0, createdAt = 3000L),
      com.example.data.model.ReadingRecord("r3", "b2", "Şeker Portakalı", 180, "s1", "Ali", "1", 3100L, 4000L, 3, createdAt = 4000L),
      com.example.data.model.ReadingRecord("r4", "b3", "Pal Sokağı Çocukları", 200, "s1", "Ali", "1", 4100L, 5000L, 4, createdAt = 5000L),
      com.example.data.model.ReadingRecord("r5", "b4", "Define Adası", 150, "s1", "Ali", "1", 5100L, 6000L, 3, createdAt = 6000L),
      com.example.data.model.ReadingRecord("r6", "b5", "Martı", 90, "s1", "Ali", "1", 6100L, 7000L, 2, createdAt = 7000L),
      com.example.data.model.ReadingRecord("r7", "b6", "Pinokyo", 120, "s1", "Ali", "1", 7100L, 8000L, 2, createdAt = 8000L),
      com.example.data.model.ReadingRecord("r8", "b7", "Heidi", 160, "s1", "Ali", "1", 8100L, 9000L, 3, createdAt = 9000L),
      com.example.data.model.ReadingRecord("r9", "b8", "Başka Öğrenci Kitabı", 300, "s2", "Ayşe", "2", 9100L, 9500L, 5, createdAt = 9500L)
    )

    val summary = libHelper.buildStudentReadingSummary(
      studentId = "s1",
      recordsForStudent = records,
      nowMs = 10_000L,
      initializedByTeacher = true
    )

    // Exact totals across all 8 records for s1 (excluding s2)
    assertEquals(8, summary.totalBooksRead)
    assertEquals(1100, summary.totalPagesRead)
    assertEquals(19, summary.totalReadingStars)
    // Strictly last 5 newest records for initial display
    assertEquals(listOf("r8", "r7", "r6", "r5", "r4"), summary.recentRecords.map { it.id })
    // Repeat-read and older-book counts preserved accurately even though b1 & b2 are outside recent 5
    assertEquals(2, summary.readBookIdCounts["b1"])
    assertEquals(1, summary.readBookIdCounts["b2"])

    // Signature is deterministic and changes when summary contents change
    val sig1 = libHelper.computeStudentReadingSummarySignature(summary)
    val sig2 = libHelper.computeStudentReadingSummarySignature(
      libHelper.buildStudentReadingSummary(
        studentId = "s1",
        recordsForStudent = records.reversed(),
        nowMs = 20_000L,
        initializedByTeacher = true
      )
    )
    assertEquals(sig1, sig2)
    assertNotEquals(sig1, libHelper.computeStudentReadingSummarySignature(summary.copy(totalBooksRead = 9)))

    // ParentLibraryHelper keeps Class Library "Okundu ✓" badges and repeat-read counts 100% accurate
    // even when only the last 5 records are loaded in memory!
    val olderBook1 = com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Küçük Prens", pageCount = 100)
    val olderBook2 = com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Şeker Portakalı", pageCount = 180)
    val unreadBook = com.example.data.model.Book(id = "b99", registrationNo = 3, name = "Okunmamış Kitap", pageCount = 80)
    val catalog = listOf(olderBook1, olderBook2, unreadBook)

    assertEquals(
      com.example.util.ParentBookStatus.COMPLETED_BY_CHILD,
      com.example.util.ParentLibraryHelper.resolveBookStatus(olderBook1, "s1", summary.recentRecords, summary)
    )
    assertEquals(
      com.example.util.ParentBookStatus.ON_SHELF,
      com.example.util.ParentLibraryHelper.resolveBookStatus(unreadBook, "s1", summary.recentRecords, summary)
    )
    val counts = com.example.util.ParentLibraryHelper.computeInventoryCounts(catalog, "s1", summary.recentRecords, summary)
    assertEquals(3, counts.all)
    assertEquals(2, counts.completedByChild)
    assertEquals(
      listOf("b1", "b2"),
      com.example.util.ParentLibraryHelper.filterInventoryBooks(
        classBooks = catalog,
        studentId = "s1",
        studentRecords = summary.recentRecords,
        query = "",
        filter = com.example.util.ParentInventoryFilter.COMPLETED_BY_CHILD,
        readingSummary = summary
      ).map { it.id }
    )
    assertEquals(
      2,
      libHelper.countPreviousReadsForBookWithSummary(summary, summary.recentRecords, "s1", "b1", "Küçük Prens")
    )

    // Merge combines newly approved live summary record with full on-demand history without duplicates
    val newlyApproved = com.example.data.model.ReadingRecord("r10", "b99", "Okunmamış Kitap", 80, "s1", "Ali", "1", 9500L, 12000L, 2, createdAt = 12000L)
    val updatedSummary = summary.copy(recentRecords = listOf(newlyApproved) + summary.recentRecords.take(4))
    val mergedFull = libHelper.mergeSummaryAndFullReadingRecords(updatedSummary, records.filter { it.studentId == "s1" })
    assertEquals(9, mergedFull.size)
    assertEquals("r10", mergedFull.first().id)
    assertEquals("r1", mergedFull.last().id)
  }

  @Test
  fun testAppUpdateMandatoryDetectionAndDailyPromptPolicy() {
    val manager = com.example.util.AppUpdateManager
    val dayMs = manager.UPDATE_AUTO_PROMPT_INTERVAL_MS
    val now = 1_765_000_000_000L

    // 1. Mandatory marker detection (Turkish & ASCII markers)
    assertTrue(manager.detectMandatoryUpdate("[ZORUNLU] Biriz v1.06.0", "Kritik iyileştirme"))
    assertTrue(manager.detectMandatoryUpdate("Biriz v1.06.0", "Bu sürüm [kritik] güvenlik yaması içerir."))
    assertTrue(manager.detectMandatoryUpdate("Biriz v1.06.0", "Zorunlu Güncelleme — lütfen kurun."))
    assertTrue(manager.detectMandatoryUpdate("Release [MANDATORY]", ""))
    assertFalse(manager.detectMandatoryUpdate("Biriz v1.06.0", "Performans ve arayüz iyileştirmeleri"))

    val mandatoryInfo = com.example.util.UpdateInfo(
      isUpdateAvailable = true,
      currentVersionName = "1.05.0",
      currentVersionCode = 1050,
      latestVersionName = "1.06.0",
      latestVersionCode = 1060,
      downloadUrl = "https://example.com/biriz.apk",
      releaseNotes = "[ZORUNLU] Yeni veritabanı optimizasyonu"
    )
    assertTrue(mandatoryInfo.isMandatoryUpdate())

    val optionalInfo = mandatoryInfo.copy(
      releaseNotes = "Küçük arayüz iyileştirmeleri",
      isMandatory = false
    )
    assertFalse(optionalInfo.isMandatoryUpdate())

    // 2. Daily 1x auto-prompt policy for standard updates; always open for mandatory updates
    assertTrue(
      manager.shouldAutoOpenUpdateDialog(
        latestVersionCode = 1060,
        isMandatory = false,
        lastPromptedVersionCode = -1,
        lastPromptedAtMs = 0L,
        nowMs = now
      )
    )
    assertFalse(
      manager.shouldAutoOpenUpdateDialog(
        latestVersionCode = 1060,
        isMandatory = false,
        lastPromptedVersionCode = 1060,
        lastPromptedAtMs = now - (dayMs - 60_000L),
        nowMs = now
      )
    )
    assertTrue(
      manager.shouldAutoOpenUpdateDialog(
        latestVersionCode = 1060,
        isMandatory = false,
        lastPromptedVersionCode = 1060,
        lastPromptedAtMs = now - dayMs,
        nowMs = now
      )
    )
    assertTrue(
      manager.shouldAutoOpenUpdateDialog(
        latestVersionCode = 1061,
        isMandatory = false,
        lastPromptedVersionCode = 1060,
        lastPromptedAtMs = now - 10_000L,
        nowMs = now
      )
    )
    assertTrue(
      manager.shouldAutoOpenUpdateDialog(
        latestVersionCode = 1060,
        isMandatory = true,
        lastPromptedVersionCode = 1060,
        lastPromptedAtMs = now - 5_000L,
        nowMs = now
      )
    )

    // 3. Banner dismissal window (24h for optional updates, never dismissed for mandatory updates)
    assertTrue(
      manager.isUpdateBannerDismissedWithinWindow(
        latestVersionCode = 1060,
        isMandatory = false,
        dismissedVersionCode = 1060,
        dismissedAtMs = now - 3_600_000L,
        nowMs = now
      )
    )
    assertFalse(
      manager.isUpdateBannerDismissedWithinWindow(
        latestVersionCode = 1060,
        isMandatory = false,
        dismissedVersionCode = 1060,
        dismissedAtMs = now - dayMs,
        nowMs = now
      )
    )
    assertFalse(
      manager.isUpdateBannerDismissedWithinWindow(
        latestVersionCode = 1061,
        isMandatory = false,
        dismissedVersionCode = 1060,
        dismissedAtMs = now - 60_000L,
        nowMs = now
      )
    )
    assertFalse(
      manager.isUpdateBannerDismissedWithinWindow(
        latestVersionCode = 1060,
        isMandatory = true,
        dismissedVersionCode = 1060,
        dismissedAtMs = now - 1_000L,
        nowMs = now
      )
    )
  }

  @Test
  fun testDailyQuizDraftProgressRestoreAndQuestionChangeSafety() {
    val q1 = com.example.data.model.DailyQuizQuestion(
      id = "q1",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "2 + 2 = ?",
      options = listOf(
        com.example.data.model.DailyQuizOption("o1a", "3"),
        com.example.data.model.DailyQuizOption("o1b", "4")
      ),
      correctOptionId = "o1b"
    )
    val q2 = com.example.data.model.DailyQuizQuestion(
      id = "q2",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "3 + 5 = ?",
      options = listOf(
        com.example.data.model.DailyQuizOption("o2a", "8"),
        com.example.data.model.DailyQuizOption("o2b", "9")
      ),
      correctOptionId = "o2a"
    )
    val q3 = com.example.data.model.DailyQuizQuestion(
      id = "q3",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      prompt = "Başkentimiz?",
      correctTextAnswer = "Ankara"
    )
    val quiz = com.example.data.model.DailyQuiz(
      id = "dq_1",
      classId = "c1",
      title = "Matematik ve Genel Kültür",
      publishDateKey = "2026-12-10",
      questions = listOf(q1, q2, q3)
    )

    val helper = com.example.util.DailyQuizPersistenceHelper

    // 1. Null draft returns fresh state with wasRestored = false
    val fresh = helper.resolveRestoredQuizDraftState(quiz, null)
    assertFalse(fresh.wasRestored)
    assertEquals(0, fresh.currentIndex)
    assertTrue(fresh.answers.isEmpty())

    // 2. Checked answer on Q2 with Q1 already answered restores exact feedback + index + answers
    val draftAtQ2Checked = com.example.data.model.DailyQuizDraftProgress(
      classId = "c1",
      quizId = "dq_1",
      studentId = "s1",
      currentIndex = 1,
      currentQuestionId = "q2",
      selectedOptionId = "o2a",
      isAnswerChecked = true,
      currentIsCorrect = true,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q1", "matematik", "o1b", isCorrect = true, earnedStars = 1),
        com.example.data.model.DailyQuestionAnswerRecord("q2", "matematik", "o2a", isCorrect = true, earnedStars = 1)
      )
    )
    val restoredQ2 = helper.resolveRestoredQuizDraftState(quiz, draftAtQ2Checked)
    assertTrue(restoredQ2.wasRestored)
    assertEquals(1, restoredQ2.currentIndex)
    assertEquals("o2a", restoredQ2.selectedOptionId)
    assertTrue(restoredQ2.isAnswerChecked)
    assertTrue(restoredQ2.currentIsCorrect)
    assertEquals(2, restoredQ2.answers.size)

    // 3. Unchecked typed answer in Q3 preserves typed text safely
    val draftAtQ3Typed = com.example.data.model.DailyQuizDraftProgress(
      classId = "c1",
      quizId = "dq_1",
      studentId = "s1",
      currentIndex = 2,
      currentQuestionId = "q3",
      typedAnswer = "Anka",
      isAnswerChecked = false,
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q1", "matematik", "o1b", isCorrect = true, earnedStars = 1),
        com.example.data.model.DailyQuestionAnswerRecord("q2", "matematik", "o2a", isCorrect = true, earnedStars = 1)
      )
    )
    val restoredQ3 = helper.resolveRestoredQuizDraftState(quiz, draftAtQ3Typed)
    assertTrue(restoredQ3.wasRestored)
    assertEquals(2, restoredQ3.currentIndex)
    assertEquals("Anka", restoredQ3.typedAnswer)
    assertFalse(restoredQ3.isAnswerChecked)

    // 4. Teacher deleted Q1 & added a removed-question answer in draft -> resolves q2 at new index 0 and drops stale Q_removed
    val editedQuiz = quiz.copy(questions = listOf(q2, q3))
    val draftWithRemovedQuestion = draftAtQ2Checked.copy(
      answers = listOf(
        com.example.data.model.DailyQuestionAnswerRecord("q_removed", "matematik", "ox", isCorrect = true, earnedStars = 1),
        com.example.data.model.DailyQuestionAnswerRecord("q2", "matematik", "o2a", isCorrect = true, earnedStars = 1)
      )
    )
    val restoredEdited = helper.resolveRestoredQuizDraftState(editedQuiz, draftWithRemovedQuestion)
    assertTrue(restoredEdited.wasRestored)
    assertEquals(0, restoredEdited.currentIndex)
    assertEquals(listOf("q2"), restoredEdited.answers.map { it.questionId })
    assertEquals("o2a", restoredEdited.selectedOptionId)
  }

  @Test
  fun testParentQuizPartitioningBekleyenCozulmusAndTaskDateOrder() {
    val sampleQ = listOf(
      com.example.data.model.DailyQuizQuestion(
        id = "q1",
        prompt = "2 + 2 kaçtır?",
        type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
        correctTextAnswer = "4",
        starReward = 1
      )
    )
    val futureScheduled = com.example.data.model.DailyQuiz(
      id = "dq_future",
      classId = "c1",
      title = "İleri Tarihli",
      publishDateKey = "2026-12-12",
      endDateKey = "2026-12-15",
      createdAt = 9000L,
      questions = sampleQ
    )
    val emptyDraftQuiz = com.example.data.model.DailyQuiz(
      id = "dq_empty",
      classId = "c1",
      title = "Boş Görev",
      publishDateKey = "2026-12-10",
      endDateKey = "2026-12-12",
      createdAt = 8500L,
      questions = emptyList()
    )
    val pendingActiveOlder = com.example.data.model.DailyQuiz(
      id = "dq_pending_active_older",
      classId = "c1",
      title = "Aktif Eski Tarihli",
      publishDateKey = "2026-12-08",
      endDateKey = "2026-12-15",
      createdAt = 5000L,
      updatedAt = 9999L, // Edited later, but task date is older than 2026-12-10
      questions = sampleQ
    )
    val pendingActiveNewer = com.example.data.model.DailyQuiz(
      id = "dq_pending_active_newer",
      classId = "c1",
      title = "Aktif Yeni Tarihli",
      publishDateKey = "2026-12-10",
      endDateKey = "2026-12-12",
      createdAt = 4000L,
      questions = sampleQ
    )
    val pendingMissedOlder = com.example.data.model.DailyQuiz(
      id = "dq_pending_missed_older",
      classId = "c1",
      title = "Süresi Geçen Eski",
      publishDateKey = "2026-12-03",
      endDateKey = "2026-12-04",
      createdAt = 7000L,
      questions = sampleQ
    )
    val pendingMissedNewer = com.example.data.model.DailyQuiz(
      id = "dq_pending_missed_newer",
      classId = "c1",
      title = "Süresi Geçen Yeni",
      publishDateKey = "2026-12-06",
      endDateKey = "2026-12-07",
      createdAt = 3000L,
      questions = sampleQ
    )
    val solvedActiveOlderDate = com.example.data.model.DailyQuiz(
      id = "dq_solved_active_older",
      classId = "c1",
      title = "Çözülen Aktif Eski",
      publishDateKey = "2026-12-09",
      endDateKey = "2026-12-14",
      createdAt = 8000L,
      questions = sampleQ
    )
    val solvedActiveNewerDate = com.example.data.model.DailyQuiz(
      id = "dq_solved_active_newer",
      classId = "c1",
      title = "Çözülen Aktif Yeni",
      publishDateKey = "2026-12-10",
      endDateKey = "2026-12-11",
      createdAt = 2000L,
      questions = sampleQ
    )
    val solvedPastOldest = com.example.data.model.DailyQuiz(
      id = "dq_solved_past_oldest",
      classId = "c1",
      title = "Çözülen Geçmiş",
      publishDateKey = "2026-12-01",
      endDateKey = "2026-12-02",
      createdAt = 9500L,
      questions = sampleQ
    )

    val partitions = com.example.util.DailyQuizAnalyticsHelper.partitionParentQuizzesByStatus(
      quizzes = listOf(
        futureScheduled,
        emptyDraftQuiz,
        pendingActiveOlder,
        pendingActiveNewer,
        pendingMissedOlder,
        pendingMissedNewer,
        solvedActiveOlderDate,
        solvedActiveNewerDate,
        solvedPastOldest
      ),
      solvedQuizIds = setOf(
        "dq_solved_active_older",
        "dq_solved_active_newer",
        "dq_solved_past_oldest"
      ),
      todayKey = "2026-12-10"
    )

    // Future and empty quizzes are excluded
    val allIds = partitions.allPublished.map { it.id }.toSet()
    assertFalse("dq_future" in allIds)
    assertFalse("dq_empty" in allIds)

    // Pending active sorted newest-to-oldest by publishDateKey DESC (2026-12-10 before 2026-12-08)
    assertEquals(
      listOf("dq_pending_active_newer", "dq_pending_active_older"),
      partitions.pendingToday.map { it.id }
    )

    // Pending missed sorted newest-to-oldest by publishDateKey DESC (2026-12-06 before 2026-12-03)
    assertEquals(
      listOf("dq_pending_missed_newer", "dq_pending_missed_older"),
      partitions.pendingMissed.map { it.id }
    )
    assertEquals(4, partitions.totalPendingCount)

    // Solved includes both active-period solved and past solved, strictly sorted newest-to-oldest by task date
    assertEquals(
      listOf("dq_solved_active_newer", "dq_solved_active_older", "dq_solved_past_oldest"),
      partitions.solved.map { it.id }
    )
  }

  @Test
  fun testNotificationReadStateTightCapsAndLightweightHomeWindows() {
    val helper = com.example.util.NotificationLifecycleHelper
    assertEquals(15, helper.MAX_SYNCED_READ_IDS)
    assertEquals(16, helper.MAX_SYNCED_SEEN_KEYS)
    assertEquals(12, helper.MAX_SYNCED_MESSAGE_IDS)

    val bloated = com.example.util.NotificationReadSyncState(
      readAllBeforeMs = 10_000L,
      baselineMs = 10_000L,
      readNotificationIds = (1..40).map { "notif_item_$it" }.toSet() + setOf("app_update_10224"),
      seenEventKeys = (1..50).map { "evt_key_$it" }.toSet(),
      dismissedMessageIds = (1..40).map { "msg_id_$it" }.toSet()
    )

    val compacted = helper.compactForCloudStorage(bloated)
    assertTrue(compacted.readNotificationIds.size <= helper.MAX_SYNCED_READ_IDS)
    assertTrue("app_update_10224" in compacted.readNotificationIds)
    assertTrue(compacted.seenEventKeys.size <= helper.MAX_SYNCED_SEEN_KEYS)
    assertTrue(compacted.dismissedMessageIds.size <= helper.MAX_SYNCED_MESSAGE_IDS)

    val afterMarkAll = helper.recordAllNotificationsRead(
      state = compacted,
      currentNotifications = listOf(
        com.example.data.model.BirizNotification(
          id = "notif_recent_1",
          title = "Test",
          message = "Test",
          timestamp = 20_000L,
          type = com.example.data.model.NotificationType.ANNOUNCEMENT,
          targetSubPageName = "ILETISIM_DUYURULAR"
        )
      ),
      currentUnreadMessageIds = (1..25).map { "unread_msg_$it" },
      currentSeenEventKeys = (1..25).map { "new_seen_$it" },
      nowMillis = 25_000L
    )
    assertEquals(25_000L, afterMarkAll.readAllBeforeMs)
    assertTrue("app_update_10224" in afterMarkAll.readNotificationIds)
    assertFalse("notif_recent_1" in afterMarkAll.readNotificationIds)
    assertTrue(afterMarkAll.seenEventKeys.size <= 12)
    assertTrue(afterMarkAll.dismissedMessageIds.size <= 10)

    // Verify lightweight home quiz & submission window limits
    assertEquals(5L, com.example.util.DailyQuizPersistenceHelper.LIVE_HOME_QUIZZES_WINDOW_LIMIT)
    assertEquals(35L, com.example.util.DailyQuizPersistenceHelper.LIVE_HOME_SUBMISSIONS_WINDOW_LIMIT)
  }

  @Test
  fun testParentStarRankingUsesAuthoritativeSummaryTotalNotTop5AndQuizHistoryMerge() {
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "Ali Kaya", gender = "Erkek"),
      com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "Ayşe Demir", gender = "Kız"),
      com.example.data.model.Student(id = "s3", studentNumber = "3", fullName = "Mehmet Yılmaz", gender = "Erkek")
    )
    // Parent only has the child's LAST 5 star records (sum = 12), NOT full history (95)!
    val truncatedRecentFive = (1..5).map { i ->
      com.example.data.model.StarRewardRecord(
        id = "r_$i",
        classId = "c1",
        studentId = "s1",
        studentName = "Ali Kaya",
        studentNumber = "1",
        categoryId = "daily_quiz",
        categoryName = "Günün Soruları",
        starCount = if (i <= 2) 3 else 2,
        note = ""
      )
    }
    assertEquals(12, truncatedRecentFive.sumOf { it.starCount })

    // Class summary has s1=92 (before latest +3), s2=90, s3=85; s1's authoritative summary already has 95
    val ranking = com.example.util.ParentPrivacyHelper.buildMaskedClassStarRanking(
      allStudents = students,
      allClassStars = truncatedRecentFive,
      linkedStudentIds = setOf("s1"),
      activeStudentId = "s1",
      maxLimit = 10,
      studentTotalsOverride = mapOf("s1" to 92, "s2" to 90, "s3" to 85),
      linkedStudentSummaryTotals = mapOf("s1" to 95)
    )

    // Child MUST rank #1 with true 95 stars — NEVER overwritten down to 12 from recent-5 list!
    assertEquals(3, ranking.size)
    assertEquals("s1", ranking[0].studentId)
    assertEquals(95, ranking[0].starCount)
    assertEquals(1, ranking[0].rank)
    assertEquals("s2", ranking[1].studentId)
    assertEquals(90, ranking[1].starCount)
    assertEquals("s3", ranking[2].studentId)
    assertEquals(85, ranking[2].starCount)

    // Narrowed live quiz submissions window (45) preserves older cached history on merge
    assertEquals(45L, com.example.util.DailyQuizPersistenceHelper.LIVE_SUBMISSIONS_WINDOW_LIMIT)
    val olderCached = com.example.data.model.DailyQuizSubmission(
      id = "q1_s1", classId = "c1", quizId = "q1", publishDateKey = "2026-12-08",
      studentId = "s1", studentName = "Ali", studentNumber = "1",
      totalQuestions = 5, correctCount = 4, completedAt = 1000L
    )
    val staleLocalCopy = com.example.data.model.DailyQuizSubmission(
      id = "q2_s1", classId = "c1", quizId = "q2", publishDateKey = "2026-12-10",
      studentId = "s1", studentName = "Ali", studentNumber = "1",
      totalQuestions = 5, correctCount = 3, completedAt = 2000L
    )
    val freshCloudCopy = staleLocalCopy.copy(correctCount = 5, completedAt = 2500L)
    val mergedSubs = com.example.util.DailyQuizPersistenceHelper.mergeSubmissionsPreservingHistory(
      recentCloud = listOf(freshCloudCopy),
      cachedLocal = listOf(staleLocalCopy, olderCached)
    )
    assertEquals(listOf("q2_s1", "q1_s1"), mergedSubs.map { it.id })
    assertEquals(5, mergedSubs.first { it.id == "q2_s1" }.correctCount)
  }

  @Test
  fun testUnlimitedDailyQuizLifecycleFormattingAndNeverLate() {
    val sampleQ = listOf(
      com.example.data.model.DailyQuizQuestion(
        id = "q1",
        prompt = "3 + 4 kaçtır?",
        type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
        correctTextAnswer = "7",
        starReward = 2
      )
    )
    val unlimitedQuiz = com.example.data.model.DailyQuiz(
      id = "dq_unlimited",
      classId = "c1",
      title = "Süresiz Tekrar Görevi",
      publishDateKey = "2026-12-11",
      endDateKey = com.example.data.model.DailyQuiz.UNLIMITED_END_DATE_KEY,
      questions = sampleQ,
      createdAt = 5000L
    )

    assertEquals("9999-12-31", com.example.data.model.DailyQuiz.UNLIMITED_END_DATE_KEY)
    assertTrue(unlimitedQuiz.isUnlimited)
    assertFalse(unlimitedQuiz.isMultiDay)
    assertTrue(com.example.util.DailyQuizAnalyticsHelper.isUnlimitedEndDateKey(unlimitedQuiz.effectiveEndDateKey))

    // Scheduled before publishDateKey, active on publishDateKey and even years later
    assertEquals(
      com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED,
      com.example.util.DailyQuizAnalyticsHelper.getQuizLifecycleStatus(unlimitedQuiz, todayKey = "2026-12-10")
    )
    assertEquals(
      com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY,
      com.example.util.DailyQuizAnalyticsHelper.getQuizLifecycleStatus(unlimitedQuiz, todayKey = "2026-12-11")
    )
    assertEquals(
      com.example.util.DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY,
      com.example.util.DailyQuizAnalyticsHelper.getQuizLifecycleStatus(unlimitedQuiz, todayKey = "2028-06-15")
    )
    assertFalse(com.example.util.DailyQuizAnalyticsHelper.isQuizLate(unlimitedQuiz, referenceDateKey = "2028-06-15"))

    // Display formatting shows Süresiz cleanly
    assertEquals("Süresiz", com.example.util.DailyQuizAnalyticsHelper.formatDeadlineCountdownLabel(unlimitedQuiz.effectiveEndDateKey, "2026-12-11"))
    assertTrue(
      com.example.util.DailyQuizAnalyticsHelper.formatDateRangeForDisplay(
        unlimitedQuiz.publishDateKey,
        unlimitedQuiz.effectiveEndDateKey
      ).endsWith("Süresiz")
    )

    // Parent partitioning keeps unlimited quiz in pendingToday (never missed)
    val parts = com.example.util.DailyQuizAnalyticsHelper.partitionParentQuizzesByStatus(
      quizzes = listOf(unlimitedQuiz),
      solvedQuizIds = emptySet(),
      todayKey = "2027-03-01"
    )
    assertEquals(listOf("dq_unlimited"), parts.pendingToday.map { it.id })
    assertTrue(parts.pendingMissed.isEmpty())
  }

  @Test
  fun testUnsolvedQuizReminderPlanAndCooldownPolicy() {
    val q = com.example.data.model.DailyQuizQuestion(
      id = "q1",
      prompt = "5 + 5 kaçtır?",
      type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
      correctTextAnswer = "10",
      starReward = 2
    )
    val unlimitedQuiz = com.example.data.model.DailyQuiz(
      id = "dq_rem_1",
      classId = "c1",
      title = "Matematik Tekrarı",
      publishDateKey = "2026-12-11",
      endDateKey = com.example.data.model.DailyQuiz.UNLIMITED_END_DATE_KEY,
      questions = listOf(q),
      createdAt = 1000L
    )
    val pastQuiz = unlimitedQuiz.copy(
      id = "dq_rem_2",
      publishDateKey = "2026-12-01",
      endDateKey = "2026-12-05"
    )
    val linkedStudent = com.example.data.model.Student(
      id = "std_1",
      studentNumber = "1",
      fullName = "AYŞE YILMAZ",
      gender = "Kız",
      parentName = "Fatma Yılmaz",
      parentEmail = "fatma@example.com"
    )
    val unlinkedStudent = com.example.data.model.Student(
      id = "std_2",
      studentNumber = "2",
      fullName = "MEHMET KAYA",
      gender = "Erkek"
    )

    val plan = com.example.util.DailyQuizAnalyticsHelper.buildUnsolvedReminderPlan(
      quiz = unlimitedQuiz,
      unsolvedStudents = listOf(linkedStudent, unlinkedStudent, linkedStudent),
      nowMs = 1_800_000_000_000L,
      todayKey = "2026-12-11"
    )
    assertEquals(listOf("std_1", "std_2"), plan.targetStudentIds)
    assertEquals(2, plan.linkedCount)
    assertEquals(1, plan.unlinkedCount)
    assertTrue(plan.body.contains("bekliyor"))
    assertTrue(plan.notifId.startsWith("dq_remind_dq_rem_1_"))

    val pastPlan = com.example.util.DailyQuizAnalyticsHelper.buildUnsolvedReminderPlan(
      quiz = pastQuiz,
      unsolvedStudents = listOf(linkedStudent),
      nowMs = 1_800_000_000_000L,
      todayKey = "2026-12-11"
    )
    assertTrue(pastPlan.body.contains("telafi"))

    // 10-minute cooldown verification
    val now = 1_000_000L
    assertTrue(com.example.util.DailyQuizAnalyticsHelper.isReminderOnCooldown(now - 60_000L, now))
    assertEquals(9, com.example.util.DailyQuizAnalyticsHelper.remainingReminderCooldownMinutes(now - 60_000L, now))
    assertFalse(com.example.util.DailyQuizAnalyticsHelper.isReminderOnCooldown(now - 11L * 60_000L, now))
    assertEquals(0, com.example.util.DailyQuizAnalyticsHelper.remainingReminderCooldownMinutes(now - 11L * 60_000L, now))
  }

  @Test
  fun testPersonalQuestionBankNormalizationFilteringFreshIdRemappingAndDedup() {
    assertEquals("Genel Tekrar", com.example.util.DailyQuizQuestionBankHelper.normalizeTopicTag("   "))
    assertEquals("Kesirler ve Ondalık", com.example.util.DailyQuizQuestionBankHelper.normalizeTopicTag("  Kesirler   ve  Ondalık  "))

    val srcQuestion = com.example.data.model.DailyQuizQuestion(
      id = "q_orig_1",
      categoryId = "matematik",
      prompt = "Bir bütünün yarısı hangi kesirle gösterilir?",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      options = listOf(
        com.example.data.model.DailyQuizOption(id = "opt_a", text = "1/2"),
        com.example.data.model.DailyQuizOption(id = "opt_b", text = "1/4")
      ),
      correctOptionId = "opt_a",
      starReward = 2
    )
    val item1 = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "bank_1",
      categoryId = "matematik",
      topicTag = "Kesirler",
      question = srcQuestion,
      createdAt = 100L,
      usageCount = 3
    )
    val item2 = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "bank_2",
      categoryId = "turkce",
      topicTag = "Noktalama",
      question = srcQuestion.copy(
        id = "q_orig_2",
        categoryId = "turkce",
        prompt = "Soru cümlesinin sonuna hangi işaret konur?"
      ),
      createdAt = 200L,
      usageCount = 1
    )

    // Filtering by category, topic, and query
    val mathOnly = com.example.util.DailyQuizQuestionBankHelper.filterItems(listOf(item1, item2), categoryIdFilter = "matematik")
    assertEquals(listOf("bank_1"), mathOnly.map { it.id })
    val queryMatched = com.example.util.DailyQuizQuestionBankHelper.filterItems(listOf(item1, item2), query = "soru cümlesinin")
    assertEquals(listOf("bank_2"), queryMatched.map { it.id })
    assertEquals(listOf("Kesirler"), com.example.util.DailyQuizQuestionBankHelper.collectDistinctTopics(listOf(item1, item2), "matematik"))

    // Fresh question clone remaps question ID, option IDs, and keeps correctOptionId pointing to "1/2"
    val cloned = com.example.util.DailyQuizQuestionBankHelper.toFreshQuizQuestion(item1)
    assertNotEquals("q_orig_1", cloned.id)
    assertEquals(2, cloned.options.size)
    assertNotEquals("opt_a", cloned.options[0].id)
    assertEquals(cloned.options[0].id, cloned.correctOptionId)
    assertEquals("1/2", cloned.options.first { it.id == cloned.correctOptionId }.text)

    // Duplicate prompt + category + topic upserts in place preserving usageCount
    val duplicateCandidate = item1.copy(id = "bank_dup_new", createdAt = 500L, usageCount = 0)
    val merged = com.example.util.DailyQuizQuestionBankHelper.mergeOrUpsertItem(listOf(item1, item2), duplicateCandidate)
    assertEquals(2, merged.size)
    val preserved = merged.first { it.id == "bank_1" }
    assertEquals(3, preserved.usageCount)
    assertEquals(500L, preserved.createdAt)
  }

  @Test
  fun testStudentDevelopmentReportCardAggregation() {
    val student = com.example.data.model.Student(
      id = "std_rpt_1",
      studentNumber = "12",
      fullName = "ZEYNEP AKSU",
      gender = "Kız"
    )
    val starRecords = listOf(
      com.example.data.model.StarRewardRecord(
        id = "sr1", classId = "c1", studentId = "std_rpt_1",
        studentName = "ZEYNEP AKSU", studentNumber = "12",
        categoryId = "matematik", categoryName = "Matematik", starCount = 6, note = "", timestamp = 100L
      ),
      com.example.data.model.StarRewardRecord(
        id = "sr2", classId = "c1", studentId = "std_rpt_1",
        studentName = "ZEYNEP AKSU", studentNumber = "12",
        categoryId = "turkce", categoryName = "Türkçe", starCount = 4, note = "", timestamp = 200L
      ),
      com.example.data.model.StarRewardRecord(
        id = "sr_other", classId = "c1", studentId = "std_other",
        studentName = "BAŞKA", studentNumber = "99",
        categoryId = "matematik", categoryName = "Matematik", starCount = 50, note = "", timestamp = 300L
      )
    )
    val books = listOf(
      com.example.data.model.Book(id = "b1", registrationNo = 1, name = "Küçük Prens", author = "Exupery", pageCount = 112, currentStudentId = "std_rpt_1"),
      com.example.data.model.Book(id = "b2", registrationNo = 2, name = "Şeker Portakalı", author = "Vasconcelos", pageCount = 180, currentStudentId = "std_other")
    )
    val readingRecords = listOf(
      com.example.data.model.ReadingRecord(id = "rr1", studentId = "std_rpt_1", studentName = "ZEYNEP AKSU", bookId = "b3", bookName = "Pino", pageCount = 60, startDate = 500L, endDate = 1000L),
      com.example.data.model.ReadingRecord(id = "rr2", studentId = "std_rpt_1", studentName = "ZEYNEP AKSU", bookId = "b4", bookName = "Alice", pageCount = 100, startDate = 1500L, endDate = 2000L)
    )
    val quizSubs = listOf(
      com.example.data.model.DailyQuizSubmission(
        id = "q1_std_rpt_1", classId = "c1", quizId = "q1", publishDateKey = "2026-12-10",
        studentId = "std_rpt_1", studentName = "ZEYNEP AKSU", studentNumber = "12",
        answers = listOf(
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "a1", categoryId = "matematik", isCorrect = true, earnedStars = 2),
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "a2", categoryId = "matematik", isCorrect = true, earnedStars = 2),
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "a3", categoryId = "turkce", isCorrect = false, earnedStars = 0)
        ),
        totalQuestions = 3, correctCount = 2, wrongCount = 1, questionStarsEarned = 4, totalStarsEarned = 4, completedAt = 3000L
      )
    )

    val report = com.example.util.StudentReportCardPdfHelper.buildStudentReportData(
      student = student,
      starRecords = starRecords,
      books = books,
      readingRecords = readingRecords,
      quizSubmissions = quizSubs,
      fallbackTotalStars = 12
    )

    // Effective total stars respects higher fallback (12 vs 10 from detailed records)
    assertEquals(12, report.totalStars)
    assertEquals(2, report.starDistribution.size)
    assertEquals("matematik", report.starDistribution.first().categoryId)
    assertEquals(60, report.starDistribution.first().sharePercent)

    // Reading stats
    assertEquals(2, report.completedBooksCount)
    assertEquals(160, report.totalPagesRead)
    assertEquals(80, report.avgPagesPerBook)
    assertEquals(listOf("Küçük Prens"), report.currentlyReadingBooks)

    // Quiz mastery + pedagogical summary note
    assertEquals(1, report.quizMastery.completedQuizCount)
    assertEquals(67, report.quizMastery.accuracyPercent)
    assertTrue(report.summaryEvaluationNote.isNotBlank())
  }

  @Test
  fun testMandatoryUpdatePolicyWithMinSupportedVersionCode() {
    val base = com.example.util.UpdateInfo(
      isUpdateAvailable = true,
      currentVersionName = "1.02.20",
      currentVersionCode = 10220,
      latestVersionName = "1.02.28",
      latestVersionCode = 10228,
      downloadUrl = "https://example.com/Biriz.apk",
      releaseNotes = "Kota ve güvenlik iyileştirmeleri",
      isMandatory = false,
      minSupportedVersionCode = 10224,
      mandatoryReason = "Eski sürüm kota koruması için güncellenmelidir."
    )
    // Below minSupportedVersionCode -> forced mandatory even when isMandatory == false
    assertTrue(base.isMandatoryUpdate())

    // At or above minSupportedVersionCode -> optional unless isMandatory == true
    val newerClient = base.copy(currentVersionCode = 10224)
    assertFalse(newerClient.isMandatoryUpdate())
    assertTrue(newerClient.copy(isMandatory = true).isMandatoryUpdate())

    // Already on latest version -> never mandatory
    assertFalse(base.copy(isUpdateAvailable = false, isMandatory = true).isMandatoryUpdate())
  }

  @Test
  fun testCrashDiagnosticsSanitizationAndDailyQuotaCap() {
    val dirtyLog = "Auth failure for veli.ahmet@gmail.com with Bearer eyJhbGciOi.payload.sig and key AIzaSyAbCdEfGhIjKlMnOpQrStUvWxYz123"
    val clean = com.example.util.AppCrashDiagnosticsHelper.sanitizeDiagnosticText(dirtyLog, maxChars = 500)
    assertFalse(clean.contains("veli.ahmet@gmail.com"))
    assertFalse(clean.contains("eyJhbGciOi"))
    assertFalse(clean.contains("AIzaSyAbCdEf"))
    assertTrue(clean.contains("[gizli-eposta]"))
    assertTrue(clean.contains("[gizli-anahtar]"))

    // Daily cloud upload cap (max 3/day)
    assertTrue(com.example.util.AppCrashDiagnosticsHelper.canUploadMoreToday("2026-12-10", 3, "2026-12-11"))
    assertTrue(com.example.util.AppCrashDiagnosticsHelper.canUploadMoreToday("2026-12-11", 2, "2026-12-11"))
    assertFalse(com.example.util.AppCrashDiagnosticsHelper.canUploadMoreToday("2026-12-11", 3, "2026-12-11"))
  }

  @Test
  fun testWeeklyClassroomSummaryAggregationAndKvkkAnonymity() {
    val cal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 11, 15, 30, 0) // Friday
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val fridayMs = cal.timeInMillis
    val weekStartMs = com.example.util.WeeklyClassroomSummaryHelper.computeWeekStartMs(fridayMs)
    val inWeekMs = weekStartMs + 2L * 24L * 60L * 60L * 1000L // Wednesday
    val lastWeekMs = weekStartMs - 3L * 24L * 60L * 60L * 1000L // Previous Friday

    val classRoom = com.example.data.model.ClassRoom(
      id = "cls_3a",
      cityName = "Ankara",
      districtName = "Çankaya",
      schoolName = "Atatürk İlkokulu",
      gradeLevel = 3,
      section = "A",
      teacherName = "Cihan Öğretmen"
    )
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "ÖZEL İSİM AYŞE", gender = "Kız"),
      com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "ÖZEL İSİM MEHMET", gender = "Erkek")
    )
    val readings = listOf(
      com.example.data.model.ReadingRecord(
        id = "r1", bookId = "b1", bookName = "Küçük Prens", pageCount = 90,
        studentId = "s1", studentName = "ÖZEL İSİM AYŞE", startDate = inWeekMs - 1000L, endDate = inWeekMs
      ),
      com.example.data.model.ReadingRecord(
        id = "r2", bookId = "b2", bookName = "Pino", pageCount = 60,
        studentId = "s2", studentName = "ÖZEL İSİM MEHMET", startDate = inWeekMs - 1000L, endDate = inWeekMs + 500L
      ),
      // Older week must be excluded
      com.example.data.model.ReadingRecord(
        id = "r_old", bookId = "b3", bookName = "Eski Kitap", pageCount = 300,
        studentId = "s1", studentName = "ÖZEL İSİM AYŞE", startDate = lastWeekMs - 1000L, endDate = lastWeekMs
      )
    )
    val quiz = com.example.data.model.DailyQuiz(
      id = "q_week",
      classId = "cls_3a",
      publishDateKey = "2026-12-09",
      title = "Çarşamba Görevi",
      createdAt = inWeekMs
    )
    val subs = listOf(
      com.example.data.model.DailyQuizSubmission(
        id = "q_week_s1", classId = "cls_3a", quizId = "q_week", publishDateKey = "2026-12-09",
        studentId = "s1", studentName = "ÖZEL İSİM AYŞE", studentNumber = "1",
        totalQuestions = 4, correctCount = 4, wrongCount = 0, questionStarsEarned = 4, totalStarsEarned = 4,
        completedAt = inWeekMs
      ),
      com.example.data.model.DailyQuizSubmission(
        id = "q_week_s2", classId = "cls_3a", quizId = "q_week", publishDateKey = "2026-12-09",
        studentId = "s2", studentName = "ÖZEL İSİM MEHMET", studentNumber = "2",
        totalQuestions = 4, correctCount = 2, wrongCount = 2, questionStarsEarned = 2, totalStarsEarned = 2,
        completedAt = inWeekMs + 1000L
      )
    )
    val stars = listOf(
      com.example.data.model.StarRewardRecord(
        id = "st1", classId = "cls_3a", studentId = "s1", studentName = "ÖZEL İSİM AYŞE", studentNumber = "1",
        categoryId = "matematik", categoryName = "Matematik", starCount = 10, note = "", timestamp = inWeekMs
      ),
      com.example.data.model.StarRewardRecord(
        id = "st2", classId = "cls_3a", studentId = "s2", studentName = "ÖZEL İSİM MEHMET", studentNumber = "2",
        categoryId = "sorumluluk", categoryName = "Sorumluluk", starCount = 6, note = "", timestamp = inWeekMs
      ),
      com.example.data.model.StarRewardRecord(
        id = "st_old", classId = "cls_3a", studentId = "s1", studentName = "ÖZEL İSİM AYŞE", studentNumber = "1",
        categoryId = "turkce", categoryName = "Türkçe", starCount = 99, note = "", timestamp = lastWeekMs
      )
    )

    val summary = com.example.util.WeeklyClassroomSummaryHelper.buildWeeklySummary(
      classRoom = classRoom,
      students = students,
      starRecords = stars,
      readingRecords = readings,
      dailyQuizzes = listOf(quiz),
      dailyQuizSubmissions = subs,
      nowMs = fridayMs
    )

    assertEquals(2, summary.weeklyBooksCompleted)
    assertEquals(150, summary.weeklyPagesRead)
    assertEquals(100, summary.weeklyQuizParticipationPercent)
    assertEquals(75, summary.weeklyQuizAccuracyPercent)
    assertEquals(16, summary.weeklyStarsTotal)
    assertEquals("matematik", summary.topStarCategories.first().categoryId)
    assertTrue(summary.suggestedTitle.contains("3/A"))
    assertTrue(summary.suggestedBody.contains("2 kitap"))
    assertTrue(summary.suggestedBody.contains("150 sayfa"))
    // KVKK check: individual student names MUST NEVER appear in weekly class bulletin
    assertFalse(summary.suggestedTitle.contains("AYŞE"))
    assertFalse(summary.suggestedBody.contains("AYŞE"))
    assertFalse(summary.suggestedBody.contains("MEHMET"))
  }

  @Test
  fun testSmartBoardQuizReviewDeckHardestFirstAndKvkkAnonymity() {
    val qEasy = com.example.data.model.DailyQuizQuestion(
      id = "q_easy",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "2 + 2 kaçtır?",
      options = listOf(
        com.example.data.model.DailyQuizOption(id = "e1", text = "4"),
        com.example.data.model.DailyQuizOption(id = "e2", text = "5")
      ),
      correctOptionId = "e1",
      categoryId = "matematik"
    )
    val qHard = com.example.data.model.DailyQuizQuestion(
      id = "q_hard",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "3/4 ile 1/4 toplamı nedir?",
      options = listOf(
        com.example.data.model.DailyQuizOption(id = "h1", text = "1"),
        com.example.data.model.DailyQuizOption(id = "h2", text = "4/8")
      ),
      correctOptionId = "h1",
      explanation = "Paydalar eşitken paylar toplanır: 4/4 = 1.",
      categoryId = "matematik"
    )
    val quiz = com.example.data.model.DailyQuiz(
      id = "qz_sb",
      classId = "cls_3a",
      publishDateKey = "2026-12-10",
      title = "Kesirler Tekrarı",
      questions = listOf(qEasy, qHard)
    )
    val subs = listOf(
      com.example.data.model.DailyQuizSubmission(
        id = "s1", classId = "cls_3a", quizId = "qz_sb", publishDateKey = "2026-12-10",
        studentId = "st_1", studentName = "GİZLİ ÖĞRENCİ ALİ", studentNumber = "1",
        answers = listOf(
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "q_easy", categoryId = "matematik", selectedOptionId = "e1", isCorrect = true, earnedStars = 1),
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "q_hard", categoryId = "matematik", selectedOptionId = "h2", isCorrect = false, earnedStars = 0)
        ),
        totalQuestions = 2, correctCount = 1, wrongCount = 1, completedAt = 1000L
      ),
      com.example.data.model.DailyQuizSubmission(
        id = "s2", classId = "cls_3a", quizId = "qz_sb", publishDateKey = "2026-12-10",
        studentId = "st_2", studentName = "GİZLİ ÖĞRENCİ VELİ", studentNumber = "2",
        answers = listOf(
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "q_easy", categoryId = "matematik", selectedOptionId = "e1", isCorrect = true, earnedStars = 1),
          com.example.data.model.DailyQuestionAnswerRecord(questionId = "q_hard", categoryId = "matematik", selectedOptionId = "h2", isCorrect = false, earnedStars = 0)
        ),
        totalQuestions = 2, correctCount = 1, wrongCount = 1, completedAt = 2000L
      )
    )

    val hardestDeck = com.example.util.DailyQuizAnalyticsHelper.buildSmartBoardQuizReviewDeck(
      quiz = quiz,
      submissions = subs,
      totalStudents = 10,
      hardestFirst = true
    )
    assertEquals(2, hardestDeck.participantCount)
    assertEquals(50, hardestDeck.overallAccuracyPercent)
    assertEquals(2, hardestDeck.questions.size)
    // Hardest question (0% accuracy) MUST come first
    assertEquals(2, hardestDeck.questions[0].originalIndex)
    assertEquals(0, hardestDeck.questions[0].accuracyPercent)
    assertTrue(hardestDeck.questions[0].needsReview)
    assertEquals(100, hardestDeck.questions[0].options.first { it.label == "B" }.pickPercent)
    assertEquals(2, hardestDeck.questions[0].options.first { it.label == "B" }.pickCount)
    assertEquals(0, hardestDeck.questions[0].options.first { it.label == "A" }.pickCount)
    // Easy question (100% accuracy) comes second
    assertEquals(1, hardestDeck.questions[1].originalIndex)
    assertEquals(100, hardestDeck.questions[1].accuracyPercent)
    assertEquals(2, hardestDeck.questions[1].options.first { it.label == "A" }.pickCount)

    // Original order mode keeps originalIndex 1 before 2
    val sequentialDeck = com.example.util.DailyQuizAnalyticsHelper.buildSmartBoardQuizReviewDeck(
      quiz = quiz,
      submissions = subs,
      totalStudents = 10,
      hardestFirst = false
    )
    assertEquals(1, sequentialDeck.questions[0].originalIndex)
    assertEquals(2, sequentialDeck.questions[1].originalIndex)
  }

  @Test
  fun testQuestionBankMergeImportedItemsSanitizationAndDedup() {
    val existingItem = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "qb_existing",
      categoryId = "matematik",
      topicTag = "Kesirler",
      question = com.example.data.model.DailyQuizQuestion(
        id = "q1",
        type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
        prompt = "Yarım hangi kesirle gösterilir?",
        correctTextAnswer = "1/2",
        categoryId = "matematik",
        starReward = 2
      ),
      createdAt = 100L,
      usageCount = 4
    )
    val importedDup = existingItem.copy(
      id = "qb_import_dup",
      question = existingItem.question.copy(starReward = 99),
      createdAt = 200L,
      usageCount = 0
    )
    val importedNew = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "qb_import_new",
      categoryId = "turkce",
      topicTag = "Eş Anlam",
      question = com.example.data.model.DailyQuizQuestion(
        id = "q2",
        type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
        prompt = "Al kelimesinin eş anlamlısı nedir?",
        correctTextAnswer = "Kırmızı",
        categoryId = "turkce",
        starReward = 0
      ),
      createdAt = 300L
    )
    val importedBlank = importedNew.copy(
      id = "qb_blank",
      question = importedNew.question.copy(prompt = "   ")
    )

    val result = com.example.util.DailyQuizQuestionBankHelper.mergeImportedItems(
      existing = listOf(existingItem),
      imported = listOf(importedDup, importedNew, importedBlank)
    )

    assertTrue(result.isSuccess)
    assertEquals(2, result.totalParsed)
    assertEquals(1, result.newlyAdded)
    assertEquals(1, result.updatedExisting)
    assertEquals(2, result.mergedList.size)
    // Clamped rewards (99 -> 10, 0 -> 1) and preserved usageCount on duplicate
    val updatedExisting = result.mergedList.first { it.id == "qb_existing" }
    assertEquals(10, updatedExisting.question.starReward)
    assertEquals(4, updatedExisting.usageCount)
    val addedNew = result.mergedList.first { it.id == "qb_import_new" }
    assertEquals(1, addedNew.question.starReward)
  }

  @Test
  fun testAcademicYearTransitionGradeSuggestionAndPlanSafety() {
    val helper = com.example.util.AcademicYearTransitionHelper
    assertEquals(2, helper.suggestNextGradeLevel(1))
    assertEquals(4, helper.suggestNextGradeLevel(3))
    assertEquals(1, helper.suggestNextGradeLevel(4))
    assertEquals(5, helper.suggestNextGradeLevel(8))
    assertEquals("B", helper.normalizeSection(" b! "))

    val classRoom = com.example.data.model.ClassRoom(
      id = "cls_3a",
      cityName = "İzmir",
      districtName = "Bornova",
      schoolName = "Cumhuriyet İlkokulu",
      gradeLevel = 3,
      section = "A",
      teacherName = "Cihan Öğretmen"
    )
    val students = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "1", fullName = "Ali", gender = "Erkek", parentEmail = "ali.veli@example.com"),
      com.example.data.model.Student(id = "s2", studentNumber = "2", fullName = "Ayşe", gender = "Kız")
    )

    val plan = helper.buildTransitionPlan(
      classRoom = classRoom,
      students = students,
      targetGradeLevel = 4,
      targetSection = "a",
      resetStars = true,
      resetReadingHistory = true,
      resetDailyQuizzes = true,
      resetAnnouncements = false
    )

    assertTrue(plan.isValid)
    assertEquals("3/A", plan.currentLabel)
    assertEquals("4/A", plan.targetLabel)
    assertEquals(2, plan.studentCount)
    assertEquals(1, plan.linkedParentCount)
    assertEquals(4, plan.preservedSummaryItems().size)
    assertEquals(3, plan.resetSummaryItems().size)
  }

  @Test
  fun testQuestionBankExcelTwoWayCompatibilityWithDailyQuizTemplate() {
    val mcItem = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "qb_mc",
      categoryId = "matematik",
      topicTag = "Çarpma İşlemi",
      question = com.example.data.model.DailyQuizQuestion(
        id = "q_mc",
        type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
        prompt = "6 x 7 işleminin sonucu kaçtır?",
        options = listOf(
          com.example.data.model.DailyQuizOption("o1", "36"),
          com.example.data.model.DailyQuizOption("o2", "42"),
          com.example.data.model.DailyQuizOption("o3", "48")
        ),
        correctOptionId = "o2",
        explanation = "6 tane 7 toplamı 42 eder.",
        categoryId = "matematik",
        starReward = 3
      ),
      createdAt = 100L
    )
    val tfItem = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "qb_tf",
      categoryId = "fen_bilimleri",
      topicTag = "Güneş Sistemi",
      question = com.example.data.model.DailyQuizQuestion(
        id = "q_tf",
        type = com.example.data.model.DailyQuestionType.TRUE_FALSE,
        prompt = "Ay kendi ışığını üreten bir yıldızdır.",
        options = listOf(
          com.example.data.model.DailyQuizOption("t1", "Doğru"),
          com.example.data.model.DailyQuizOption("t2", "Yanlış")
        ),
        correctOptionId = "t2",
        explanation = "Ay güneşten aldığı ışığı yansıtır.",
        categoryId = "fen_bilimleri",
        starReward = 2
      ),
      createdAt = 200L
    )
    val saItem = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "qb_sa",
      categoryId = "turkce",
      topicTag = "Eş Anlam",
      question = com.example.data.model.DailyQuizQuestion(
        id = "q_sa",
        type = com.example.data.model.DailyQuestionType.SHORT_ANSWER,
        prompt = "Konuk kelimesinin eş anlamlısı nedir?",
        correctTextAnswer = "Misafir",
        explanation = "Konuk ve misafir eş anlamlıdır.",
        categoryId = "turkce",
        starReward = 1
      ),
      createdAt = 300L
    )

    // 1) Question Bank -> XLSX -> Daily Quiz parser (must be 100% compatible with Günün Soruları)
    val bankXlsxBytes = com.example.util.DailyQuizExcelHelper.writeQuestionBankXlsxBytes(listOf(mcItem, tfItem, saItem))
    val rowsFromBank = com.example.util.DailyQuizExcelHelper.parseXlsxBytes(bankXlsxBytes)
    val dailyQuizParsed = com.example.util.DailyQuizExcelHelper.parseSpreadsheetRows(
      rows = rowsFromBank,
      defaultCategoryId = "matematik",
      defaultStarReward = 1
    )
    assertEquals(3, dailyQuizParsed.items.size)
    assertEquals(com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE, dailyQuizParsed.items[0].question.type)
    assertEquals("42", dailyQuizParsed.items[0].question.options.first { it.id == dailyQuizParsed.items[0].question.correctOptionId }.text)
    assertEquals("Çarpma İşlemi", dailyQuizParsed.items[0].topicTag)
    assertEquals(com.example.data.model.DailyQuestionType.TRUE_FALSE, dailyQuizParsed.items[1].question.type)
    assertEquals("Yanlış", dailyQuizParsed.items[1].question.options.first { it.id == dailyQuizParsed.items[1].question.correctOptionId }.text)
    assertEquals(com.example.data.model.DailyQuestionType.SHORT_ANSWER, dailyQuizParsed.items[2].question.type)
    assertEquals("Misafir", dailyQuizParsed.items[2].question.correctTextAnswer)

    // 2) Question Bank -> XLSX -> Question Bank importer (preserves topics & all 3 types)
    val bankReimport = com.example.util.DailyQuizQuestionBankHelper.importFromExcelOrCsvBytes(
      existing = emptyList(),
      bytes = bankXlsxBytes
    )
    assertTrue(bankReimport.isSuccess)
    assertEquals(3, bankReimport.newlyAdded)
    assertTrue(bankReimport.mergedList.any { it.topicTag == "Çarpma İşlemi" && it.question.starReward == 3 })
    assertTrue(bankReimport.mergedList.any { it.topicTag == "Güneş Sistemi" && it.question.type == com.example.data.model.DailyQuestionType.TRUE_FALSE })
    assertTrue(bankReimport.mergedList.any { it.topicTag == "Eş Anlam" && it.question.correctTextAnswer == "Misafir" })

    // 3) Unmodified 10-column Günün Soruları Excel template -> Question Bank importer
    val templateBytes = com.example.util.DailyQuizExcelHelper.writeTemplateXlsxBytes()
    val templateImport = com.example.util.DailyQuizQuestionBankHelper.importFromExcelOrCsvBytes(
      existing = emptyList(),
      bytes = templateBytes
    )
    assertTrue(templateImport.isSuccess)
    assertEquals(4, templateImport.newlyAdded)
    assertTrue(templateImport.mergedList.all { it.topicTag == "Genel Tekrar" })
  }

  @Test
  fun testClassroomDutyRotation_fairNoConsecutiveRepeat() {
    val students = (1..8).map { idx ->
      com.example.data.model.Student(
        id = "s_$idx",
        studentNumber = (100 + idx).toString(),
        fullName = "Öğrenci $idx",
        gender = if (idx % 2 == 0) "Kız" else "Erkek"
      )
    }
    val initial = com.example.util.ClassroomDutyRotationHelper.DutyRotationState(
      roles = com.example.util.ClassroomDutyRotationHelper.defaultRoles()
    )
    val week1 = com.example.util.ClassroomDutyRotationHelper.rotateFairly(
      currentState = initial,
      students = students,
      weekKey = "2026-W10",
      weekLabel = "2–6 Mart"
    )
    val week1Ids = week1.assignments.map { it.studentId }.toSet()
    assertEquals(4, week1Ids.size)

    val week2 = com.example.util.ClassroomDutyRotationHelper.rotateFairly(
      currentState = week1,
      students = students,
      weekKey = "2026-W11",
      weekLabel = "9–13 Mart"
    )
    val week2Ids = week2.assignments.map { it.studentId }.toSet()
    assertEquals(4, week2Ids.size)
    // 8 öğrenci, 4 görev → 2. haftada önceki haftadan kimse üst üste gelmemeli
    assertTrue(week1Ids.intersect(week2Ids).isEmpty())
    // Her öğrencinin 2 hafta sonunda görev sayısı 1 olmalı (tam adil dağılım)
    assertEquals(8, week2.assignmentCounts.size)
    assertTrue(week2.assignmentCounts.values.all { it == 1 })
  }

  @Test
  fun testSilenceBarometerEngine_levelAndZoneClassification() {
    val (quietLevel, quietDb) = com.example.util.SilenceBarometerEngine.computeLevelAndDb(150.0)
    val (loudLevel, loudDb) = com.example.util.SilenceBarometerEngine.computeLevelAndDb(18000.0)
    assertTrue(quietLevel < loudLevel)
    assertTrue(quietDb < loudDb)
    assertEquals(
      com.example.util.SilenceBarometerEngine.SilenceZone.CALM,
      com.example.util.SilenceBarometerEngine.classifyZone(levelPercent = 25, calmThreshold = 42)
    )
    assertEquals(
      com.example.util.SilenceBarometerEngine.SilenceZone.WHISPER,
      com.example.util.SilenceBarometerEngine.classifyZone(levelPercent = 50, calmThreshold = 42)
    )
    assertEquals(
      com.example.util.SilenceBarometerEngine.SilenceZone.LOUD,
      com.example.util.SilenceBarometerEngine.classifyZone(levelPercent = 85, calmThreshold = 42)
    )
  }

  @Test
  fun testSilenceBarometerEngine_accumulateCalmMillis() {
    var totalSeconds = 0
    var carry = 0L

    // 550ms + 550ms sakin kalma -> 1 saniye, 100ms kalan
    val (sec1, carry1) = com.example.util.SilenceBarometerEngine.accumulateCalmMillis(true, 550L, carry)
    totalSeconds += sec1
    carry = carry1
    assertEquals(0, totalSeconds)
    assertEquals(550L, carry)

    val (sec2, carry2) = com.example.util.SilenceBarometerEngine.accumulateCalmMillis(true, 550L, carry)
    totalSeconds += sec2
    carry = carry2
    assertEquals(1, totalSeconds)
    assertEquals(100L, carry)

    // Sesli bölgeye geçildiğinde saniye eklenmez ve artık ms sıfırlanır
    val (sec3, carry3) = com.example.util.SilenceBarometerEngine.accumulateCalmMillis(false, 900L, carry)
    totalSeconds += sec3
    carry = carry3
    assertEquals(1, totalSeconds)
    assertEquals(0L, carry)
  }

  @Test
  fun testSilenceBarometerEngine_dbCalibrationAndTeacherVoice() {
    // 1) 10 kademeli ölçek geniş aralıkta (Kademe 1 -> 10) monotonik artmalı
    assertEquals(10, com.example.util.SilenceBarometerEngine.SENSITIVITY_LEVELS.size)
    val step1 = com.example.util.SilenceBarometerEngine.levelForStep(1)
    val step10 = com.example.util.SilenceBarometerEngine.levelForStep(10)
    assertTrue(step1.calmThreshold < step10.calmThreshold)
    assertTrue(step10.calmThreshold >= 90)

    // 2) Geniş aralıklı negatif dB kalibrasyon ofseti (-35 dB gibi) yüksek mikrofon girişini düşürmeli
    val (uncalPct, uncalDb) = com.example.util.SilenceBarometerEngine.computeLevelAndDb(12000.0, 0)
    val (calPct, calDb) = com.example.util.SilenceBarometerEngine.computeLevelAndDb(12000.0, -35)
    assertTrue(calDb < uncalDb)
    assertTrue(calPct < uncalPct)
    assertEquals(uncalDb - 35, calDb)

    // 3) Öğretmen ders sesi ~82 dB ölçülürse otomatik kalibrasyon -22 dB ofset önermeli
    //    ve öğretmen sesi önerilen kademe ile CALM (yeşil) bölgede kalmalı
    val voiceSamples = listOf(74.0, 78.0, 80.0, 81.0, 82.0, 83.0, 84.0)
    val res = com.example.util.SilenceBarometerEngine.calibrateFromTeacherVoiceSamples(
      rawDbSamples = voiceSamples,
      currentThresholdPercent = 54
    )
    assertEquals(-22, res.offsetDb)
    assertTrue(res.calibratedVoiceDb in 58..62)
    assertTrue(res.recommendedStep >= 7)
    assertTrue(res.recommendedThresholdPercent >= com.example.util.SilenceBarometerEngine.levelForStep(7).calmThreshold)

    val (postVoicePct, _) = com.example.util.SilenceBarometerEngine.applyDbCalibration(82.0, res.offsetDb)
    assertEquals(
      com.example.util.SilenceBarometerEngine.SilenceZone.CALM,
      com.example.util.SilenceBarometerEngine.classifyZone(postVoicePct, res.recommendedThresholdPercent)
    )
  }

  @Test
  fun testSilenceBarometerEngine_proportionalFiveStarReward() {
    // 10 dk (600 sn) hedef, 15 yıldız ödülü -> her 120 sn = 1/5 dilim = +3 yıldız
    val beforeFirst = com.example.util.SilenceBarometerEngine.computeEarnedStarProgress(119, 600, 15)
    assertEquals(0, beforeFirst.litSegments)
    assertEquals(0, beforeFirst.earnedStars)

    val oneFifth = com.example.util.SilenceBarometerEngine.computeEarnedStarProgress(120, 600, 15)
    assertEquals(1, oneFifth.litSegments)
    assertEquals(3, oneFifth.earnedStars)

    val threeFifths = com.example.util.SilenceBarometerEngine.computeEarnedStarProgress(390, 600, 20)
    assertEquals(3, threeFifths.litSegments)
    assertEquals(12, threeFifths.earnedStars)

    val fourFifths = com.example.util.SilenceBarometerEngine.computeEarnedStarProgress(240, 300, 10)
    assertEquals(4, fourFifths.litSegments)
    assertEquals(8, fourFifths.earnedStars)

    val fullDone = com.example.util.SilenceBarometerEngine.computeEarnedStarProgress(650, 600, 5)
    assertEquals(5, fullDone.litSegments)
    assertEquals(5, fullDone.earnedStars)
  }

  @Test
  fun testOverdueBookReminderHelper_detects14PlusDaysAndBuildsPoliteText() {
    val now = 1_750_000_000_000L
    val dayMs = 86_400_000L
    val students = listOf(
      com.example.data.model.Student("st1", "101", "Ali Yılmaz", "Erkek", parentName = "Ayşe Yılmaz", parentEmail = "ayse@example.com"),
      com.example.data.model.Student("st2", "102", "Zeynep Demir", "Kız", parentName = "Mehmet Demir", parentEmail = "mehmet@example.com")
    )
    val books = listOf(
      com.example.data.model.Book(
        id = "b1",
        registrationNo = 1,
        name = "Küçük Prens",
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment("st1", "Ali Yılmaz", now - (17 * dayMs))
        )
      ),
      com.example.data.model.Book(
        id = "b2",
        registrationNo = 2,
        name = "Şeker Portakalı",
        status = "Okunuyor",
        activeAssignments = listOf(
          com.example.data.model.ActiveAssignment("st2", "Zeynep Demir", now - (5 * dayMs))
        )
      )
    )
    val overdue = com.example.util.OverdueBookReminderHelper.findOverdueLoans(
      books = books,
      students = students,
      thresholdDays = 14,
      nowMs = now
    )
    assertEquals(1, overdue.size)
    assertEquals("st1", overdue.first().studentId)
    assertEquals(17, overdue.first().daysElapsed)

    val (title, body) = com.example.util.OverdueBookReminderHelper.buildPoliteReminderMessage("Ali Yılmaz", overdue)
    assertTrue(title.contains("Kitaplık"))
    assertTrue(body.contains("Ali") && body.contains("Küçük Prens") && body.contains("17"))
  }

  @Test
  fun testReinforcementQuizBuilder_flagsWeakCategoryAndCreatesDraft() {
    val weakQuestion = com.example.data.model.DailyQuizQuestion(
      id = "q_math_1",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "36 / 4 kaçtır?",
      options = listOf(
        com.example.data.model.DailyQuizOption("o1", "8"),
        com.example.data.model.DailyQuizOption("o2", "9")
      ),
      correctOptionId = "o2",
      categoryId = "matematik",
      starReward = 2
    )
    val strongQuestion = com.example.data.model.DailyQuizQuestion(
      id = "q_tr_1",
      type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
      prompt = "Ak kelimesinin eş anlamlısı?",
      options = listOf(
        com.example.data.model.DailyQuizOption("t1", "Beyaz"),
        com.example.data.model.DailyQuizOption("t2", "Siyah")
      ),
      correctOptionId = "t1",
      categoryId = "turkce",
      starReward = 1
    )
    val quiz = com.example.data.model.DailyQuiz(
      id = "dq_orig",
      classId = "cls_1",
      publishDateKey = "2026-03-10",
      title = "Günlük Karma",
      questions = listOf(weakQuestion, strongQuestion)
    )
    val report = com.example.util.DailyQuizAnalyticsHelper.DailyQuizReportSummary(
      quiz = quiz,
      solvedSubmissions = emptyList(),
      unsolvedStudents = emptyList(),
      totalStudents = 10,
      participationPercent = 100,
      averageAccuracyPercent = 65,
      totalStarsDistributed = 15,
      fullScoreCount = 3,
      questionStats = listOf(
        com.example.util.DailyQuizAnalyticsHelper.QuestionDifficultyStat(
          questionIndex = 0,
          question = weakQuestion,
          totalAnswered = 10,
          correctCount = 4,
          wrongCount = 6,
          accuracyPercent = 40
        ),
        com.example.util.DailyQuizAnalyticsHelper.QuestionDifficultyStat(
          questionIndex = 1,
          question = strongQuestion,
          totalAnswered = 10,
          correctCount = 9,
          wrongCount = 1,
          accuracyPercent = 90
        )
      )
    )
    val bankItem = com.example.util.DailyQuizQuestionBankHelper.QuestionBankItem(
      id = "bank_1",
      categoryId = "matematik",
      topicTag = "Bölme İşlemi",
      question = weakQuestion.copy(id = "q_bank_math", prompt = "48 / 6 kaçtır?")
    )

    val insights = com.example.util.ReinforcementQuizBuilder.analyzeWeakCategoriesAndSuggest(
      report = report,
      bankItems = listOf(bankItem)
    )
    assertEquals(1, insights.size)
    assertEquals("matematik", insights.first().categoryId)
    assertEquals(40, insights.first().accuracyPercent)
    assertEquals(1, insights.first().bankMatchCount)
    assertTrue(insights.first().suggestedQuestions.any { it.prompt == "48 / 6 kaçtır?" })

    val draft = com.example.util.ReinforcementQuizBuilder.buildReinforcementDraftQuiz(
      classId = "cls_1",
      teacherName = "Cihan Özel",
      insight = insights.first()
    )
    assertTrue(draft.id.startsWith("dq_"))
    assertTrue(draft.title.contains("Matematik"))
    assertTrue(draft.questions.isNotEmpty())
  }

  @Test
  fun testStudentMilestoneBadgesHelper_readingStreakAndStarMilestones() {
    val summary = com.example.util.StudentMilestoneBadgesHelper.computeMilestonesFromMetrics(
      completedBooksCount = 12,
      totalStars = 65,
      quizStreakDays = 5,
      perfectQuizCount = 3
    )
    val ids = summary.earnedBadges.map { it.id }.toSet()
    assertTrue("books_5" in ids)
    assertTrue("books_10" in ids)
    assertFalse("books_20" in ids)
    assertTrue("streak_5" in ids)
    assertTrue("perfect_3" in ids)
    assertTrue("stars_50" in ids)
    assertNotNull(summary.nextReadingGoal)
  }

  @Test
  fun testFullClassArchiveExcelHelper_generatesValid5SheetXlsx() {
    val classRoom = com.example.data.model.ClassRoom(
      id = "cls_4d",
      schoolName = "Süleyman Sami Kepenek İlkokulu",
      cityName = "İzmir",
      districtName = "Bornova",
      gradeLevel = 4,
      section = "D",
      teacherName = "Cihan Özel",
      teacherEmail = "cihan@example.com"
    )
    val student = com.example.data.model.Student(
      id = "s1",
      studentNumber = "101",
      fullName = "Elif Kaya",
      gender = "Kız",
      parentName = "Selin Kaya",
      parentEmail = "selin@example.com"
    )
    val book = com.example.data.model.Book(
      id = "b1",
      registrationNo = 1,
      name = "Küçük Prens",
      author = "Antoine de Saint-Exupéry",
      pageCount = 112,
      status = "Rafta"
    )
    val snapshot = com.example.util.FullClassArchiveExcelHelper.FullClassArchiveSnapshot(
      classRoom = classRoom,
      students = listOf(student),
      books = listOf(book),
      readingRecords = emptyList(),
      readingSummaries = mapOf(
        "s1" to com.example.data.model.StudentReadingSummary(
          studentId = "s1",
          totalBooksRead = 6,
          totalPagesRead = 640
        )
      ),
      starRecords = listOf(
        com.example.data.model.StarRewardRecord(
          id = "sr1",
          classId = "cls_4d",
          studentId = "s1",
          studentName = "Elif Kaya",
          studentNumber = "101",
          categoryId = "sorumluluk",
          categoryName = "Sorumluluk",
          starCount = 5,
          note = "Sessizlik barometresi"
        )
      ),
      starTotals = mapOf("s1" to 55),
      quizzes = emptyList(),
      submissions = emptyList(),
      questionBank = emptyList()
    )

    val xlsxBytes = com.example.util.FullClassArchiveExcelHelper.writeFullClassArchiveXlsxBytes(snapshot)
    assertTrue(xlsxBytes.size > 500)

    val entryNames = mutableSetOf<String>()
    var workbookXml = ""
    var sheet2Xml = ""
    java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(xlsxBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entryNames.add(entry.name)
        when (entry.name) {
          "xl/workbook.xml" -> workbookXml = zis.readBytes().toString(Charsets.UTF_8)
          "xl/worksheets/sheet2.xml" -> sheet2Xml = zis.readBytes().toString(Charsets.UTF_8)
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }
    assertTrue("xl/worksheets/sheet1.xml" in entryNames)
    assertTrue("xl/worksheets/sheet2.xml" in entryNames)
    assertTrue("xl/worksheets/sheet3.xml" in entryNames)
    assertTrue("xl/worksheets/sheet4.xml" in entryNames)
    assertTrue("xl/worksheets/sheet5.xml" in entryNames)
    assertTrue(workbookXml.contains("Sınıf Özeti"))
    assertTrue(workbookXml.contains("Soru Bankası"))
    assertTrue(sheet2Xml.contains("Elif Kaya"))
    assertTrue(sheet2Xml.contains("Kitap Kurdu"))
  }

  @Test
  fun testWeeklyClassroomSummary_oldCatchUpQuizzesDoNotDiluteParticipation() {
    val cal = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 12, 12, 10, 0) // Saturday 12 Dec
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val satMs = cal.timeInMillis
    val weekStartMs = com.example.util.WeeklyClassroomSummaryHelper.computeWeekStartMs(satMs)
    val wedMs = weekStartMs + 2L * 86_400_000L

    val classRoom = com.example.data.model.ClassRoom(
      id = "cls_4d",
      cityName = "İzmir",
      districtName = "Bornova",
      schoolName = "Kepenek İlkokulu",
      gradeLevel = 4,
      section = "D",
      teacherName = "Cihan Özel"
    )
    val students = (1..10).map { i ->
      com.example.data.model.Student(id = "s$i", studentNumber = "$i", fullName = "Öğrenci $i", gender = "Kız")
    }
    // 2 quizzes published this week + 1 freshly published today (0 solves) + 4 old quizzes from last month
    val quizzes = listOf(
      com.example.data.model.DailyQuiz(id = "q_mon", classId = "cls_4d", publishDateKey = "2026-12-07", title = "Pzt", createdAt = weekStartMs),
      com.example.data.model.DailyQuiz(id = "q_wed", classId = "cls_4d", publishDateKey = "2026-12-09", title = "Çar", createdAt = wedMs),
      com.example.data.model.DailyQuiz(id = "q_sat_new", classId = "cls_4d", publishDateKey = "2026-12-12", title = "Yeni", createdAt = satMs),
      com.example.data.model.DailyQuiz(id = "q_old_1", classId = "cls_4d", publishDateKey = "2026-11-20", title = "Eski 1"),
      com.example.data.model.DailyQuiz(id = "q_old_2", classId = "cls_4d", publishDateKey = "2026-11-21", title = "Eski 2"),
      com.example.data.model.DailyQuiz(id = "q_old_3", classId = "cls_4d", publishDateKey = "2026-11-22", title = "Eski 3"),
      com.example.data.model.DailyQuiz(id = "q_old_4", classId = "cls_4d", publishDateKey = "2026-11-23", title = "Eski 4")
    )
    val subs = mutableListOf<com.example.data.model.DailyQuizSubmission>()
    // 9 out of 10 students solved both q_mon and q_wed -> true weekly participation is 90%
    for (i in 1..9) {
      subs.add(
        com.example.data.model.DailyQuizSubmission(
          id = "q_mon_s$i", classId = "cls_4d", quizId = "q_mon", publishDateKey = "2026-12-07",
          studentId = "s$i", studentName = "Öğrenci $i", studentNumber = "$i",
          totalQuestions = 5, correctCount = 5, wrongCount = 0, completedAt = wedMs
        )
      )
      subs.add(
        com.example.data.model.DailyQuizSubmission(
          id = "q_wed_s$i", classId = "cls_4d", quizId = "q_wed", publishDateKey = "2026-12-09",
          studentId = "s$i", studentName = "Öğrenci $i", studentNumber = "$i",
          totalQuestions = 5, correctCount = 4, wrongCount = 1, completedAt = wedMs
        )
      )
    }
    // 1 student did 4 catch-up solves on old November quizzes during this week
    listOf("q_old_1", "q_old_2", "q_old_3", "q_old_4").forEach { oldId ->
      subs.add(
        com.example.data.model.DailyQuizSubmission(
          id = "${oldId}_s1", classId = "cls_4d", quizId = oldId, publishDateKey = "2026-11-20",
          studentId = "s1", studentName = "Öğrenci 1", studentNumber = "1",
          totalQuestions = 5, correctCount = 5, wrongCount = 0, completedAt = wedMs
        )
      )
    }

    val summary = com.example.util.WeeklyClassroomSummaryHelper.buildWeeklySummary(
      classRoom = classRoom,
      students = students,
      starRecords = emptyList(),
      readingRecords = emptyList(),
      dailyQuizzes = quizzes,
      dailyQuizSubmissions = subs,
      nowMs = satMs
    )

    // Must count ONLY the 2 active weekly quizzes (not the 4 old catch-up quizzes or unstarted today quiz)
    assertEquals(2, summary.weeklyQuizzesCount)
    assertEquals(90, summary.weeklyQuizParticipationPercent)
    assertEquals(18, summary.weeklyQuizSubmissionsCount)
    assertEquals(4, summary.catchUpQuizSubmissionsCount)
    assertEquals("5.242", com.example.util.WeeklyClassroomSummaryHelper.formatTrNumber(5242))
    assertEquals("Sorumluluk", com.example.util.WeeklyClassroomSummaryHelper.shortCategoryLabel("Sorumluluk Sahibi Öğrenci"))
  }

  @Test
  fun testReadingPaceAnalysisOverlappingIntervalsAndFakeDetection() {
    val tz = java.util.TimeZone.getTimeZone("Europe/Istanbul")
    fun dayMs(year: Int, monthOneBased: Int, day: Int, hour: Int = 12): Long {
      return java.util.Calendar.getInstance(tz).apply {
        set(year, monthOneBased - 1, day, hour, 0, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val sNormal = com.example.data.model.Student(id = "st_1", studentNumber = "12", fullName = "Elif Yılmaz", gender = "Kız")
    val sFake = com.example.data.model.Student(id = "st_2", studentNumber = "15", fullName = "Mert Kaya", gender = "Erkek")

    val records = listOf(
      // User's exact example for Elif:
      // Book A: 80 pages across 17-20 Eylül (4 days inclusive) -> 20.0 sf/gün
      com.example.data.model.ReadingRecord(
        id = "r1",
        bookId = "b1",
        bookName = "Küçük Prens",
        pageCount = 80,
        studentId = sNormal.id,
        studentName = sNormal.fullName,
        studentNumber = sNormal.studentNumber,
        startDate = dayMs(2026, 9, 17),
        endDate = dayMs(2026, 9, 20)
      ),
      // Book B: 160 pages across 18-25 Eylül (8 days inclusive) -> 20.0 sf/gün
      com.example.data.model.ReadingRecord(
        id = "r2",
        bookId = "b2",
        bookName = "Şeker Portakalı",
        pageCount = 160,
        studentId = sNormal.id,
        studentName = sNormal.fullName,
        studentNumber = sNormal.studentNumber,
        startDate = dayMs(2026, 9, 18),
        endDate = dayMs(2026, 9, 25)
      ),
      // Fake reading scenario for Mert: 3 books stacked onto 18-19 Eylül (2 days) -> 150 sf/gün!
      com.example.data.model.ReadingRecord(
        id = "r3",
        bookId = "b3",
        bookName = "Kitap 1",
        pageCount = 100,
        studentId = sFake.id,
        studentName = sFake.fullName,
        studentNumber = sFake.studentNumber,
        startDate = dayMs(2026, 9, 18),
        endDate = dayMs(2026, 9, 19)
      ),
      com.example.data.model.ReadingRecord(
        id = "r4",
        bookId = "b4",
        bookName = "Kitap 2",
        pageCount = 100,
        studentId = sFake.id,
        studentName = sFake.fullName,
        studentNumber = sFake.studentNumber,
        startDate = dayMs(2026, 9, 18),
        endDate = dayMs(2026, 9, 19)
      ),
      com.example.data.model.ReadingRecord(
        id = "r5",
        bookId = "b5",
        bookName = "Kitap 3",
        pageCount = 100,
        studentId = sFake.id,
        studentName = sFake.fullName,
        studentNumber = sFake.studentNumber,
        startDate = dayMs(2026, 9, 18),
        endDate = dayMs(2026, 9, 19)
      )
    )

    val summary = com.example.util.ReadingPaceAnalysisHelper.analyzeClass(
      students = listOf(sNormal, sFake),
      records = records,
      suspiciousThresholdPagesPerDay = 100,
      timeZone = tz
    )

    // Risk-first sorting places suspicious student first
    assertEquals(2, summary.studentReports.size)
    assertEquals(1, summary.suspiciousStudentsCount)
    assertEquals(1, summary.normalStudentsCount)
    assertEquals(sFake.id, summary.studentReports[0].student.id)
    assertEquals(com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS, summary.studentReports[0].overallRisk)
    assertEquals(150.0, summary.studentReports[0].peakDailyPages, 0.001)
    assertEquals(3, summary.studentReports[0].maxConcurrentBooks)

    // Verify Elif's exact overlapping day-by-day math
    val elifReport = summary.studentReports.first { it.student.id == sNormal.id }
    assertEquals(com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel.NORMAL, elifReport.overallRisk)
    assertEquals(9, elifReport.activeDaysCount) // 17..25 Eylül inclusive = 9 days
    assertEquals(240, elifReport.totalPages)
    assertEquals(40.0, elifReport.peakDailyPages, 0.001)
    assertEquals(2, elifReport.maxConcurrentBooks)
    assertEquals(3, elifReport.overlapDaysCount) // 18, 19, 20 Eylül
    assertEquals(240.0 / 9.0, elifReport.averageDailyPages, 0.001)

    // Verify interval compression: 17 Eyl (1g, 20 sf), 18-20 Eyl (3g, 40 sf, 2 books), 21-25 Eyl (5g, 20 sf)
    assertEquals(3, elifReport.intervals.size)
    assertEquals(1, elifReport.intervals[0].dayCount)
    assertEquals(20.0, elifReport.intervals[0].dailyPages, 0.001)
    assertEquals(1, elifReport.intervals[0].concurrentBooksCount)

    assertEquals(3, elifReport.intervals[1].dayCount)
    assertEquals(40.0, elifReport.intervals[1].dailyPages, 0.001)
    assertEquals(2, elifReport.intervals[1].concurrentBooksCount)

    assertEquals(5, elifReport.intervals[2].dayCount)
    assertEquals(20.0, elifReport.intervals[2].dailyPages, 0.001)
    assertEquals(1, elifReport.intervals[2].concurrentBooksCount)
  }

  @Test
  fun testReadingPaceAnalysisTeacherApprovalMarksNotSuspiciousAndPreservesUntouchedState() {
    val tz = java.util.TimeZone.getTimeZone("Europe/Istanbul")
    fun dayMs(year: Int, monthOneBased: Int, day: Int): Long {
      return java.util.Calendar.getInstance(tz).apply {
        set(year, monthOneBased - 1, day, 12, 0, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val st = com.example.data.model.Student(id = "st_rev", studentNumber = "9", fullName = "Kerem Demir", gender = "Erkek")
    // Two separate suspicious bursts:
    // Burst 1: 18-19 Eylül (200 sf -> 100 sf/g)
    // Burst 2: 24 Eylül (150 sf -> 150 sf/g)
    val records = listOf(
      com.example.data.model.ReadingRecord(
        id = "rec_1", bookId = "b1", bookName = "Kalın Roman 1", pageCount = 200,
        studentId = st.id, studentName = st.fullName, studentNumber = st.studentNumber,
        startDate = dayMs(2026, 9, 18), endDate = dayMs(2026, 9, 19)
      ),
      com.example.data.model.ReadingRecord(
        id = "rec_2", bookId = "b2", bookName = "Kalın Roman 2", pageCount = 150,
        studentId = st.id, studentName = st.fullName, studentNumber = st.studentNumber,
        startDate = dayMs(2026, 9, 24), endDate = dayMs(2026, 9, 24)
      )
    )

    // 1. Hiçbir işlem yapılmazsa her şey şüpheli olarak kalır
    val untouched = com.example.util.ReadingPaceAnalysisHelper.analyzeClass(
      students = listOf(st),
      records = records,
      suspiciousThresholdPagesPerDay = 100,
      timeZone = tz
    )
    assertEquals(1, untouched.suspiciousStudentsCount)
    val untouchedRep = untouched.studentReports.first()
    assertEquals(com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS, untouchedRep.overallRisk)
    assertEquals("Şüpheli", com.example.util.ReadingPaceAnalysisHelper.studentStatusLabel(untouchedRep))
    assertNull(untouchedRep.approvalNote)
    assertFalse(untouchedRep.isFullyTeacherApproved)

    // 2. Öğretmen yalnızca 18-19 Eylül aralığını inceleyip onaylarsa -> o aralık "Şüpheli Değil", 24 Eylül hâlâ "Şüpheli"
    val partialKeys = untouchedRep.intervals[0].dayKeys.map {
      com.example.util.ReadingPaceAnalysisHelper.approvalKey(st.id, it)
    }.toSet()
    val partial = com.example.util.ReadingPaceAnalysisHelper.analyzeClass(
      students = listOf(st),
      records = records,
      suspiciousThresholdPagesPerDay = 100,
      approvedDayKeys = partialKeys,
      timeZone = tz
    )
    val partialRep = partial.studentReports.first()
    assertEquals(1, partial.suspiciousStudentsCount)
    assertEquals(com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS, partialRep.overallRisk)
    assertFalse(partialRep.isFullyTeacherApproved)
    assertTrue(partialRep.intervals[0].isTeacherApproved)
    assertEquals("Şüpheli Değil", com.example.util.ReadingPaceAnalysisHelper.intervalStatusLabel(partialRep.intervals[0]))
    assertFalse(partialRep.intervals[1].isTeacherApproved)
    assertEquals("Şüpheli", com.example.util.ReadingPaceAnalysisHelper.intervalStatusLabel(partialRep.intervals[1]))

    // 3. Öğretmen 24 Eylül'ü de onaylarsa -> öğrenci "Şüpheli Değil" ve açıklama "Öğretmen onayladı"
    val fullKeys = partialKeys + untouchedRep.intervals[1].dayKeys.map {
      com.example.util.ReadingPaceAnalysisHelper.approvalKey(st.id, it)
    }
    val approved = com.example.util.ReadingPaceAnalysisHelper.analyzeClass(
      students = listOf(st),
      records = records,
      suspiciousThresholdPagesPerDay = 100,
      approvedDayKeys = fullKeys,
      timeZone = tz
    )
    assertEquals(0, approved.suspiciousStudentsCount)
    assertEquals(1, approved.approvedStudentsCount)
    val approvedRep = approved.studentReports.first()
    assertEquals(com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel.NORMAL, approvedRep.overallRisk)
    assertTrue(approvedRep.isFullyTeacherApproved)
    assertEquals("Şüpheli Değil", com.example.util.ReadingPaceAnalysisHelper.studentStatusLabel(approvedRep))
    assertEquals("Öğretmen onayladı", approvedRep.approvalNote)
    assertTrue(approvedRep.flagReasons.isEmpty())
  }

  @Test
  fun testDailyQuizUnlimitedNeverLateNextDayAwardsFullStars() {
    val questions = (1..5).map { idx ->
      com.example.data.model.DailyQuizQuestion(
        id = "q_$idx",
        type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
        prompt = "Soru $idx",
        options = listOf(
          com.example.data.model.DailyQuizOption(id = "a", text = "Doğru"),
          com.example.data.model.DailyQuizOption(id = "b", text = "Yanlış")
        ),
        correctOptionId = "a",
        categoryId = "sosyal_bilgiler",
        starReward = 1
      )
    }
    val unlimitedQuiz = com.example.data.model.DailyQuiz(
      id = "dq_unlimited_dec12",
      classId = "cls_4d",
      title = "Milli Kültürümüz",
      publishDateKey = "2026-12-12",
      endDateKey = com.example.data.model.DailyQuiz.UNLIMITED_END_DATE_KEY,
      questions = questions,
      bonusEnabled = true,
      bonusStars = 5,
      bonusCategoryId = "ogretmen_ozel"
    )

    assertTrue(unlimitedQuiz.isUnlimited)
    assertFalse(com.example.util.DailyQuizAnalyticsHelper.isQuizLate(unlimitedQuiz, "2026-12-13"))
    assertFalse(com.example.util.DailyQuizAnalyticsHelper.isQuizLate(unlimitedQuiz, "2027-06-01"))

    val student = com.example.data.model.Student(id = "st_441", studentNumber = "441", fullName = "KÜRŞAD ADEM CEBECİ", gender = "Erkek")
    val answers = questions.map { q ->
      com.example.data.model.DailyQuestionAnswerRecord(
        questionId = q.id,
        categoryId = q.categoryId,
        selectedOptionId = "a",
        isCorrect = true,
        earnedStars = 1
      )
    }

    val plan = com.example.util.DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
      quiz = unlimitedQuiz,
      student = student,
      answers = answers,
      parentEmail = "veli@example.com",
      parentName = "Veli",
      referenceDateKey = "2026-12-13"
    )

    assertFalse(plan.submission.isLateSubmission)
    assertEquals(5, plan.submission.questionStarsEarned)
    assertEquals(5, plan.submission.bonusStarsEarned)
    assertEquals(10, plan.submission.totalStarsEarned)
    assertEquals(2, plan.starRecords.size)
    assertEquals(10, plan.starRecords.sumOf { it.starCount })
  }

  @Test
  fun testDailyQuizMissedStarRecoveryDetectsOldApkLateSubmissionAndIsIdempotent() {
    val questions = (1..5).map { idx ->
      com.example.data.model.DailyQuizQuestion(
        id = "q_$idx",
        type = com.example.data.model.DailyQuestionType.MULTIPLE_CHOICE,
        prompt = "Soru $idx",
        options = listOf(com.example.data.model.DailyQuizOption(id = "a", text = "A")),
        correctOptionId = "a",
        categoryId = "sosyal_bilgiler",
        starReward = 1
      )
    }
    val unlimitedQuiz = com.example.data.model.DailyQuiz(
      id = "dq_unlimited_dec12",
      classId = "cls_4d",
      title = "Milli Kültürümüz",
      publishDateKey = "2026-12-12",
      endDateKey = com.example.data.model.DailyQuiz.UNLIMITED_END_DATE_KEY,
      questions = questions,
      bonusEnabled = true,
      bonusStars = 5,
      bonusCategoryId = "ogretmen_ozel"
    )
    val expiredSingleDayQuiz = com.example.data.model.DailyQuiz(
      id = "dq_expired_dec10",
      classId = "cls_4d",
      title = "Eski Tek Günlük Görev",
      publishDateKey = "2026-12-10",
      endDateKey = "2026-12-10",
      questions = questions,
      bonusEnabled = true,
      bonusStars = 5,
      bonusCategoryId = "ogretmen_ozel"
    )

    val dec13NoonMs = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 13, 11, 30, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    val kursad = com.example.data.model.Student(id = "st_441", studentNumber = "441", fullName = "KÜRŞAD ADEM CEBECİ", gender = "Erkek")
    val yigit = com.example.data.model.Student(id = "st_420", studentNumber = "420", fullName = "YİĞİT EFE ŞEN", gender = "Erkek")

    val zeroStarAnswers = questions.map { q ->
      com.example.data.model.DailyQuestionAnswerRecord(
        questionId = q.id,
        categoryId = q.categoryId,
        selectedOptionId = "a",
        isCorrect = true,
        earnedStars = 0
      )
    }
    val validAnswers = questions.map { q ->
      com.example.data.model.DailyQuestionAnswerRecord(
        questionId = q.id,
        categoryId = q.categoryId,
        selectedOptionId = "a",
        isCorrect = true,
        earnedStars = 1
      )
    }

    val kursadMismarkedSub = com.example.data.model.DailyQuizSubmission(
      id = "${unlimitedQuiz.id}_${kursad.id}",
      quizId = unlimitedQuiz.id,
      classId = "cls_4d",
      publishDateKey = "2026-12-12",
      studentId = kursad.id,
      studentName = kursad.fullName,
      studentNumber = kursad.studentNumber,
      answers = zeroStarAnswers,
      correctCount = 5,
      wrongCount = 0,
      totalQuestions = 5,
      questionStarsEarned = 0,
      bonusStarsEarned = 0,
      totalStarsEarned = 0,
      isLateSubmission = true,
      completedAt = dec13NoonMs
    )
    val yigitNormalSub = com.example.data.model.DailyQuizSubmission(
      id = "${unlimitedQuiz.id}_${yigit.id}",
      quizId = unlimitedQuiz.id,
      classId = "cls_4d",
      publishDateKey = "2026-12-12",
      studentId = yigit.id,
      studentName = yigit.fullName,
      studentNumber = yigit.studentNumber,
      answers = validAnswers,
      correctCount = 5,
      wrongCount = 0,
      totalQuestions = 5,
      questionStarsEarned = 5,
      bonusStarsEarned = 5,
      totalStarsEarned = 10,
      isLateSubmission = false,
      completedAt = dec13NoonMs
    )
    val genuineLateSubOnExpiredQuiz = kursadMismarkedSub.copy(
      id = "${expiredSingleDayQuiz.id}_${kursad.id}",
      quizId = expiredSingleDayQuiz.id,
      publishDateKey = "2026-12-10"
    )

    val detected = com.example.util.DailyQuizAnalyticsHelper.findMismarkedLateSubmissions(
      quizzes = listOf(unlimitedQuiz, expiredSingleDayQuiz),
      submissions = listOf(kursadMismarkedSub, yigitNormalSub, genuineLateSubOnExpiredQuiz),
      students = listOf(kursad, yigit),
      existingStarRecords = emptyList()
    )

    // Yalnızca Kürşad'ın süresiz görevdeki hatalı telafi kaydı yakalanmalı (Yiğit zaten aldı, eski tek günlük görev gerçekten geç)
    assertEquals(1, detected.size)
    val item = detected.first()
    assertEquals(kursad.id, item.repairedSubmission.studentId)
    assertFalse(item.repairedSubmission.isLateSubmission)
    assertEquals(10, item.totalMissingStars)
    assertEquals(10, item.repairedSubmission.totalStarsEarned)
    assertEquals(2, item.missingStarRecords.size)
    assertTrue(item.missingStarRecords.any { it.id == "dqstar_${unlimitedQuiz.id}_${kursad.id}_sosyal_bilgiler" && it.starCount == 5 })
    assertTrue(item.missingStarRecords.any { it.id == "dqbonus_${unlimitedQuiz.id}_${kursad.id}" && it.starCount == 5 })

    // Onarım sonrası (submission düzeltildi + deterministik starRecords eklendi) tekrar çalıştırıldığında 0 sonuç dönmeli (idempotent)
    val afterRecovery = com.example.util.DailyQuizAnalyticsHelper.findMismarkedLateSubmissions(
      quizzes = listOf(unlimitedQuiz, expiredSingleDayQuiz),
      submissions = listOf(item.repairedSubmission, yigitNormalSub, genuineLateSubOnExpiredQuiz),
      students = listOf(kursad, yigit),
      existingStarRecords = item.missingStarRecords
    )
    assertTrue(afterRecovery.isEmpty())
  }

  @Test
  fun testFirestoreListenerHubCloseChannelIfIdleAndByPrefix() {
    val hub = com.example.util.FirestoreListenerHub
    hub.clearAll()
    hub.onAppForegroundChanged(true)
    try {
      var closedHome = 0
      var closedActive1 = 0
      var closedActive2 = 0
      var closedOther = 0

      val homeReg = hub.subscribe<String>(
        key = "daily_quizzes_home:cls1",
        createUpstream = { emit ->
          emit("home")
          com.google.firebase.firestore.ListenerRegistration { closedHome++ }
        },
        onUpdate = {},
        keepAliveMs = 15L * 60_000L
      )
      val active1Reg = hub.subscribe<String>(
        key = "daily_quiz_submissions_active:cls1:q1",
        createUpstream = { emit ->
          emit("a1")
          com.google.firebase.firestore.ListenerRegistration { closedActive1++ }
        },
        onUpdate = {},
        keepAliveMs = 15L * 60_000L
      )
      val active2Reg = hub.subscribe<String>(
        key = "daily_quiz_submissions_active:cls1:q2",
        createUpstream = { emit ->
          emit("a2")
          com.google.firebase.firestore.ListenerRegistration { closedActive2++ }
        },
        onUpdate = {},
        keepAliveMs = 15L * 60_000L
      )
      val otherReg = hub.subscribe<String>(
        key = "stars:cls1",
        createUpstream = { emit ->
          emit("s")
          com.google.firebase.firestore.ListenerRegistration { closedOther++ }
        },
        onUpdate = {},
        keepAliveMs = 15L * 60_000L
      )

      // Active subscribers must never be evicted
      assertFalse(hub.closeChannelIfIdle("daily_quizzes_home:cls1"))
      assertEquals(0, closedHome)

      // Once unsubscribed (sitting in keep-alive warm pool), closeChannelIfIdle closes immediately even in foreground
      homeReg?.remove()
      assertEquals(0, closedHome)
      assertTrue(hub.closeChannelIfIdle("daily_quizzes_home:cls1"))
      assertEquals(1, closedHome)
      assertFalse(hub.closeChannelIfIdle("daily_quizzes_home:cls1"))

      // Unsubscribe active1 and other; keep active2 subscribed
      active1Reg?.remove()
      otherReg?.remove()
      val closedByPrefix = hub.closeIdleChannelsByPrefix("daily_quiz_submissions_active:cls1:")
      assertEquals(1, closedByPrefix)
      assertEquals(1, closedActive1)
      assertEquals(0, closedActive2) // still has active subscriber
      assertEquals(0, closedOther)   // different prefix

      active2Reg?.remove()
    } finally {
      hub.clearAll()
    }
  }

  @Test
  fun testDailyQuizIncrementalSubmissionWatermark() {
    val helper = com.example.util.DailyQuizPersistenceHelper
    assertNull(helper.computeIncrementalSubmissionWatermarkMs(emptyList()))

    val zeroSub = com.example.data.model.DailyQuizSubmission(
      id = "q1_s1",
      quizId = "q1",
      classId = "cls1",
      publishDateKey = "2026-12-14",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      completedAt = 0L
    )
    assertNull(helper.computeIncrementalSubmissionWatermarkMs(listOf(zeroSub)))

    val older = zeroSub.copy(id = "q1_s2", studentId = "s2", completedAt = 1_000_000L)
    val newer = zeroSub.copy(id = "q1_s3", studentId = "s3", completedAt = 1_500_000L)
    assertEquals(
      1_500_000L - helper.INCREMENTAL_WATERMARK_OVERLAP_MS,
      helper.computeIncrementalSubmissionWatermarkMs(listOf(older, newer))
    )

    // Clamps to >= 1L when overlap exceeds timestamp
    val tiny = zeroSub.copy(id = "q1_s4", studentId = "s4", completedAt = 2_000L)
    assertEquals(1L, helper.computeIncrementalSubmissionWatermarkMs(listOf(tiny), overlapMs = 5_000L))
  }

  @Test
  fun testStaticScheduleTtlSyncDecision() {
    val helper = com.example.util.SchedulePersistenceHelper
    val ttl = helper.STATIC_SYNC_TTL_MS
    val base = 10_000_000L

    // Never synced -> always sync
    assertTrue(helper.shouldRunTtlSync(lastSyncAtMs = 0L, nowMs = base, ttlMs = ttl))
    // Within TTL -> skip sync
    assertFalse(helper.shouldRunTtlSync(lastSyncAtMs = base, nowMs = base + ttl - 1L, ttlMs = ttl))
    // Exactly at or past TTL -> sync
    assertTrue(helper.shouldRunTtlSync(lastSyncAtMs = base, nowMs = base + ttl, ttlMs = ttl))
    assertTrue(helper.shouldRunTtlSync(lastSyncAtMs = base, nowMs = base + ttl + 5_000L, ttlMs = ttl))
    // Backward clock skew -> sync safely
    assertTrue(helper.shouldRunTtlSync(lastSyncAtMs = base, nowMs = base - 1_000L, ttlMs = ttl))
  }

  @Test
  fun testGiftEventShuffleDeterminismAndPerStudentUniqueness() {
    val engine = com.example.data.model.GiftEventEngine
    val baseBoxes = listOf(30, 35, 40, 45)

    val s1First = engine.shuffleBoxesForStudent(baseBoxes, "ny_2026", "stu_1")
    val s1Second = engine.shuffleBoxesForStudent(baseBoxes, "ny_2026", "stu_1")
    assertEquals(s1First, s1Second)
    assertEquals(baseBoxes.sorted(), s1First.sorted())

    // Across 20 distinct students, shuffled orders should produce multiple distinct permutations
    val distinctOrders = (1..20).map { idx ->
      engine.shuffleBoxesForStudent(baseBoxes, "ny_2026", "stu_$idx")
    }.toSet()
    assertTrue("Expected distinct box permutations across students, got $distinctOrders", distinctOrders.size >= 4)
  }

  @Test
  fun testGiftEventMultiSessionPeerSharingFairnessAndGuardrails() {
    val engine = com.example.data.model.GiftEventEngine
    val everyoneRule = com.example.data.model.GiftSharingRule.EVERYONE_AT_LEAST_ONE
    val freeRule = com.example.data.model.GiftSharingRule.FREE_CHOICE_MAX_TEN

    // 1) Config box guardrail: 25 students -> 24 classmates -> box value 20 must fail in EVERYONE mode
    assertNotNull(engine.validateConfigBoxes(listOf(20, 25, 30, 35), everyoneRule, studentCount = 25))
    assertNull(engine.validateConfigBoxes(listOf(25, 30, 35, 40), everyoneRule, studentCount = 25))
    // In FREE_CHOICE mode, 15/20/25/30 is completely valid
    assertNull(engine.validateConfigBoxes(listOf(15, 20, 25, 30), freeRule, studentCount = 25))

    // 2) Multi-session fairness: 5 classmates, won 15 stars, EVERYONE_AT_LEAST_ONE, max 10 per friend
    val classmates = listOf("f1", "f2", "f3", "f4", "f5")
    // Session 1: f1 can get at most 15 - 4 (reserved for f2..f5) = 11 -> capped at 10
    assertEquals(
      10,
      engine.maxAddableStarsForFriend("f1", classmates, wonStars = 15, alreadySentMap = emptyMap(), draftDeltaMap = emptyMap(), sharingRule = everyoneRule)
    )
    // Partial send: send 6 to f1 and 2 to f2 (total 8 used, 7 left, 3 classmates still ungifted -> valid!)
    assertNull(
      engine.validateSendBatch("me", classmates, wonStars = 15, alreadySentMap = emptyMap(), draftDeltaMap = mapOf("f1" to 6, "f2" to 2), sharingRule = everyoneRule)
    )
    // Trapping send: trying to send 10 to f1 and 4 to f2 (14 used, 1 left, 3 ungifted -> blocked!)
    assertNotNull(
      engine.validateSendBatch("me", classmates, wonStars = 15, alreadySentMap = emptyMap(), draftDeltaMap = mapOf("f1" to 10, "f2" to 4), sharingRule = everyoneRule)
    )

    // Session 2: resuming with alreadySent = {f1: 6, f2: 2}, remaining = 7, ungifted = {f3, f4, f5} (3 friends)
    val alreadySent = mapOf("f1" to 6, "f2" to 2)
    // f1 headroom is 10-6=4, safe pool is 7-3=4 -> max 4 more
    assertEquals(
      4,
      engine.maxAddableStarsForFriend("f1", classmates, wonStars = 15, alreadySentMap = alreadySent, draftDeltaMap = emptyMap(), sharingRule = everyoneRule)
    )
    // Trying to send +5 to f1 (6+5=11 > 10) must be rejected
    assertNotNull(
      engine.validateSendBatch("me", classmates, wonStars = 15, alreadySentMap = alreadySent, draftDeltaMap = mapOf("f1" to 5), sharingRule = everyoneRule)
    )
    // 1-tap pre-fill assigns 1 star only to f3, f4, f5
    val prefilled = engine.buildPreFillEveryoneOneStarDraft(classmates, wonStars = 15, alreadySentMap = alreadySent)
    assertEquals(mapOf("f3" to 1, "f4" to 1, "f5" to 1), prefilled)

    // Self-gifting is always rejected
    assertNotNull(
      engine.validateSendBatch("me", classmates, wonStars = 15, alreadySentMap = emptyMap(), draftDeltaMap = mapOf("me" to 1), sharingRule = freeRule)
    )
  }

  @Test
  fun testGiftEventThemesCountdownVisibilityAndDeterministicStarRecords() {
    val engine = com.example.data.model.GiftEventEngine
    val now = 1_767_200_000_000L

    // All 7 themes must have 4 box colors, 4 ribbon colors, and non-empty wish tags
    assertEquals(7, com.example.data.model.GiftEventTheme.entries.size)
    com.example.data.model.GiftEventTheme.entries.forEach { t ->
      assertEquals(4, t.boxPaletteHex.size)
      assertEquals(4, t.ribbonPaletteHex.size)
      assertTrue(t.wishTags.isNotEmpty())
      assertTrue(t.defaultGreetingTemplate.contains("[Öğrenci Adı]"))
    }

    // Window statuses
    val baseCfg = com.example.data.model.GiftEventConfig(
      campaignId = "ny_2026",
      isEnabled = false,
      openImmediately = false,
      scheduledRevealAtMs = now + 3_600_000L,
      hasEndTime = true,
      endAtMs = now + 7_200_000L,
      theme = com.example.data.model.GiftEventTheme.YILBASI
    )
    assertEquals(com.example.data.model.GiftEventWindowStatus.DISABLED, engine.resolveWindowStatus(baseCfg, now))
    assertEquals(com.example.data.model.GiftEventWindowStatus.SCHEDULED_LOCKED, engine.resolveWindowStatus(baseCfg.copy(isEnabled = true), now))
    assertEquals(com.example.data.model.GiftEventWindowStatus.ACTIVE, engine.resolveWindowStatus(baseCfg.copy(isEnabled = true, openImmediately = true), now))
    assertEquals(com.example.data.model.GiftEventWindowStatus.ENDED, engine.resolveWindowStatus(baseCfg.copy(isEnabled = true, openImmediately = true), now + 7_200_001L))

    // Silent test student isolation
    val silentCfg = baseCfg.copy(isEnabled = true, testOnlyStudentId = "stu_test")
    assertTrue(engine.isVisibleForStudent(silentCfg, "stu_test"))
    assertFalse(engine.isVisibleForStudent(silentCfg, "stu_real_parent"))

    // Greeting personalization & deterministic peer gift star records
    assertTrue(engine.formatTeacherGreeting("Merhaba [Öğrenci Adı]!", "Zeynep").contains("Zeynep"))
    val sender = com.example.data.model.Student(id = "s1", fullName = "Ali Yılmaz", gender = "Erkek", studentNumber = "1")
    val recipient = com.example.data.model.Student(id = "s2", fullName = "Ayşe Demir", gender = "Kız", studentNumber = "2")
    val records = engine.buildPeerGiftStarRecords(
      classId = "cls_1",
      config = baseCfg.copy(isEnabled = true),
      sender = sender,
      recipientsById = mapOf("s2" to recipient),
      deltaAllocations = mapOf("s2" to 5),
      wishTag = "Yeni yılda hep gülümse!",
      batchSeq = 2,
      timestampMs = now
    )
    assertEquals(1, records.size)
    assertEquals("giftshare_ny_2026_s1_to_s2_b2", records.first().id)
    assertEquals(5, records.first().starCount)
    assertTrue(records.first().note.contains("Ali Yılmaz'dan sana Yılbaşı Hediyesi"))
    assertTrue(records.first().note.contains("Yeni yılda hep gülümse!"))
  }

  @Test
  fun testBirthdayGiftSecrecyAndParentGiftHistoryParsing() {
    val engine = com.example.data.model.GiftEventEngine
    val futureEntry = com.example.data.model.BirthdayGiftEntry(
      studentId = "s_bday",
      scheduledDateYmd = "2026-12-25",
      starCount = 100
    )

    fun epochForYmd(year: Int, monthOneBased: Int, day: Int): Long {
      val cal = java.util.Calendar.getInstance()
      cal.set(year, monthOneBased - 1, day, 12, 0, 0)
      cal.set(java.util.Calendar.MILLISECOND, 0)
      return cal.timeInMillis
    }

    // 1) Total secrecy before scheduled date; reveal on and after date
    assertFalse(engine.isBirthdayGiftRevealedToday(futureEntry, nowMs = epochForYmd(2026, 12, 24)))
    assertTrue(engine.isBirthdayGiftRevealedToday(futureEntry, nowMs = epochForYmd(2026, 12, 25)))
    assertTrue(engine.isBirthdayGiftRevealedToday(futureEntry, nowMs = epochForYmd(2026, 12, 26)))
    assertFalse(engine.isBirthdayGiftRevealedToday(futureEntry.copy(scheduledDateYmd = ""), nowMs = epochForYmd(2026, 12, 25)))

    // 2) Deterministic Birthday Star Record & Received Gift History Parsing
    val student = com.example.data.model.Student(id = "s_bday", fullName = "Elif Kaya", gender = "Kız", studentNumber = "12")
    val bdayStar = engine.buildBirthdayGiftStarRecord(
      classId = "cls_1",
      student = student,
      entry = futureEntry,
      timestampMs = 1_766_650_000_000L
    )
    assertEquals("giftbday_2026-12-25_s_bday", bdayStar.id)
    assertEquals(100, bdayStar.starCount)
    assertEquals(com.example.data.model.GiftEventEngine.GIFT_CATEGORY_ID, bdayStar.categoryId)

    val parsedBday = engine.parseReceivedGiftHistoryRow(bdayStar)
    assertEquals("Öğretmenin", parsedBday.personName)
    assertTrue(parsedBday.occasionText.contains("Doğum Günü"))
    assertEquals(100, parsedBday.stars)

    // Peer gift received row
    val peerStar = com.example.data.model.StarRewardRecord(
      id = "giftshare_ny2026_s2_to_s_bday_b1",
      classId = "cls_1",
      studentId = "s_bday",
      studentName = "Elif Kaya",
      studentNumber = "12",
      categoryId = com.example.data.model.GiftEventEngine.GIFT_CATEGORY_ID,
      categoryName = "🎁 Arkadaştan Yılbaşı Hediyesi",
      starCount = 8,
      note = "🎁 Ali Yılmaz'dan sana Yılbaşı Hediyesi • Yeni yılda hep gülümse!",
      timestamp = 1_766_700_000_000L
    )
    val parsedPeer = engine.parseReceivedGiftHistoryRow(peerStar)
    assertEquals("Ali Yılmaz", parsedPeer.personName)
    assertTrue(parsedPeer.occasionText.contains("Yılbaşı Hediyesi"))
    assertEquals(8, parsedPeer.stars)

    // 3) Sent gift history rows ordered newest-first
    val claimOlder = com.example.data.model.GiftEventClaim(
      campaignId = "c_old",
      studentId = "s_bday",
      eventLabel = "23 Nisan Hediyesi",
      sharedAllocations = mapOf("s2" to 6),
      lastSharedAt = 1_700_000_000_000L
    )
    val claimNewer = com.example.data.model.GiftEventClaim(
      campaignId = "c_new",
      studentId = "s_bday",
      eventLabel = "Yılbaşı Hediyesi",
      sharedAllocations = mapOf("s3" to 10),
      lastSharedAt = 1_766_700_000_000L
    )
    val sentRows = engine.buildSentGiftHistoryRows(
      claims = listOf(claimOlder, claimNewer),
      studentsById = mapOf(
        "s2" to com.example.data.model.Student(id = "s2", fullName = "Ali Yılmaz", gender = "Erkek", studentNumber = "1"),
        "s3" to com.example.data.model.Student(id = "s3", fullName = "Zeynep Ak", gender = "Kız", studentNumber = "3")
      )
    )
    assertEquals(2, sentRows.size)
    assertEquals("Zeynep Ak", sentRows[0].personName)
    assertEquals("Yılbaşı Hediyesi", sentRows[0].occasionText)
    assertEquals(10, sentRows[0].stars)
    assertEquals("Ali Yılmaz", sentRows[1].personName)
    assertEquals("23 Nisan Hediyesi", sentRows[1].occasionText)
    assertEquals(6, sentRows[1].stars)

    // 4) User Guide reflects Gift Events & Birthday updates
    assertEquals("25 Aralık 2026", com.example.util.AppUserGuideContent.LAST_UPDATED_DATE)
    assertTrue(com.example.util.AppUserGuideContent.sections.any { it.id == "gift_events" })
    assertEquals(
      (1..com.example.util.AppUserGuideContent.sections.size).toList(),
      com.example.util.AppUserGuideContent.sections.map { it.order }
    )
  }

  @Test
  fun testBirthdayPeerGiftingWindowBalanceCapAndHistory() {
    val engine = com.example.data.model.GiftEventEngine
    val entry = com.example.data.model.BirthdayGiftEntry(
      studentId = "s_bday",
      scheduledDateYmd = "2026-12-20",
      starCount = 100
    )

    fun epochForYmdHour(year: Int, monthOneBased: Int, day: Int, hour: Int = 12): Long {
      val cal = java.util.Calendar.getInstance()
      cal.set(year, monthOneBased - 1, day, hour, 0, 0)
      cal.set(java.util.Calendar.MILLISECOND, 0)
      return cal.timeInMillis
    }

    // 1) 1-week (7-day) window: active on Dec 20..26, inactive before Dec 20 and from Dec 27 onward
    assertFalse(engine.isBirthdayPeerGiftingActiveNow(entry, windowDays = 7, nowMs = epochForYmdHour(2026, 12, 19, 23)))
    assertTrue(engine.isBirthdayPeerGiftingActiveNow(entry, windowDays = 7, nowMs = epochForYmdHour(2026, 12, 20, 0)))
    assertTrue(engine.isBirthdayPeerGiftingActiveNow(entry, windowDays = 7, nowMs = epochForYmdHour(2026, 12, 26, 23)))
    assertFalse(engine.isBirthdayPeerGiftingActiveNow(entry, windowDays = 7, nowMs = epochForYmdHour(2026, 12, 27, 0)))

    // 2) Active entries exclude recipient themselves and respect peerGiftingEnabled toggle
    val cfg = com.example.data.model.BirthdayGiftScheduleConfig(
      peerGiftingEnabled = true,
      maxPeerGiftStars = 50,
      peerWindowDays = 7,
      entries = mapOf("s_bday" to entry)
    )
    val day2Ms = epochForYmdHour(2026, 12, 22, 10)
    assertEquals(1, engine.activePeerBirthdayEntriesForSender(cfg, "s_friend", day2Ms).size)
    assertTrue(engine.activePeerBirthdayEntriesForSender(cfg, "s_bday", day2Ms).isEmpty())
    assertTrue(engine.activePeerBirthdayEntriesForSender(cfg.copy(peerGiftingEnabled = false), "s_friend", day2Ms).isEmpty())

    // 3) Validation: caps at 50 and sender's available stars, blocks 0 balance and repeat sends
    assertNotNull(engine.validateBirthdayPeerGiftSend("s_friend", "s_bday", senderAvailableStars = 0, amount = 10, alreadySent = false, entry = entry, scheduleConfig = cfg, nowMs = day2Ms))
    assertNotNull(engine.validateBirthdayPeerGiftSend("s_friend", "s_bday", senderAvailableStars = 100, amount = 51, alreadySent = false, entry = entry, scheduleConfig = cfg, nowMs = day2Ms))
    assertNotNull(engine.validateBirthdayPeerGiftSend("s_friend", "s_bday", senderAvailableStars = 20, amount = 25, alreadySent = false, entry = entry, scheduleConfig = cfg, nowMs = day2Ms))
    assertNotNull(engine.validateBirthdayPeerGiftSend("s_friend", "s_bday", senderAvailableStars = 80, amount = 25, alreadySent = true, entry = entry, scheduleConfig = cfg, nowMs = day2Ms))
    assertNull(engine.validateBirthdayPeerGiftSend("s_friend", "s_bday", senderAvailableStars = 80, amount = 50, alreadySent = false, entry = entry, scheduleConfig = cfg, nowMs = day2Ms))

    // 4) Star records & balance deduction without corrupting earned category/weekly stats
    val sender = com.example.data.model.Student(id = "s_friend", fullName = "Ali Yılmaz", gender = "Erkek", studentNumber = "1")
    val recipient = com.example.data.model.Student(id = "s_bday", fullName = "Elif Kaya", gender = "Kız", studentNumber = "12")
    val earnedRecord = com.example.data.model.StarRewardRecord(
      id = "star_earned_1",
      classId = "cls_1",
      studentId = sender.id,
      studentName = sender.fullName,
      studentNumber = sender.studentNumber,
      categoryId = "cat_math",
      categoryName = "Matematik",
      starCount = 80,
      note = "",
      timestamp = day2Ms - 3_600_000L
    )
    val (creditRec, debitRec) = engine.buildBirthdayPeerGiftStarRecords(
      classId = "cls_1",
      sender = sender,
      recipient = recipient,
      scheduledDateYmd = entry.scheduledDateYmd,
      stars = 35,
      wishNote = "İyi ki doğdun!",
      timestampMs = day2Ms
    )
    assertEquals("giftbdaypeer_2026-12-20_s_bday_from_s_friend", creditRec.id)
    assertEquals(35, creditRec.starCount)
    assertEquals("bdaygiftsent_2026-12-20_s_bday_from_s_friend", debitRec.id)
    assertEquals(-35, debitRec.starCount)
    assertTrue(engine.isValidStarDelta(debitRec.id, debitRec.categoryId, debitRec.starCount))

    val senderSummary = com.example.data.repository.StarRewardPersistenceHelper.buildStudentStarSummary(
      classId = "cls_1",
      studentId = sender.id,
      recordsForStudent = listOf(earnedRecord, debitRec),
      initializedByTeacher = true,
      nowMs = day2Ms
    )
    assertEquals(45, senderSummary.totalStars)
    assertEquals(80, senderSummary.thisWeekStars)
    assertEquals(80, senderSummary.categoryTotals["Matematik"])

    val totalsMap = com.example.data.repository.StarRewardPersistenceHelper.buildStudentTotalsMap(
      listOf(earnedRecord, debitRec, creditRec)
    )
    assertEquals(45, totalsMap[sender.id])
    assertEquals(35, totalsMap[recipient.id])

    // 5) History parsing for both received & sent lists
    val parsedCredit = engine.parseReceivedGiftHistoryRow(creditRec)
    assertEquals("Ali Yılmaz", parsedCredit.personName)
    assertEquals(35, parsedCredit.stars)
    assertEquals("🎂", parsedCredit.emoji)

    val sentRows = engine.buildSentGiftHistoryRows(
      claims = emptyList(),
      studentsById = mapOf(recipient.id to recipient),
      birthdayPeerGifts = listOf(
        com.example.data.model.BirthdayPeerGiftRecord(
          id = "bdaypeer_2026-12-20_s_bday_from_s_friend",
          recipientId = recipient.id,
          recipientName = recipient.fullName,
          senderId = sender.id,
          senderName = sender.fullName,
          scheduledDateYmd = entry.scheduledDateYmd,
          stars = 35,
          wishNote = "İyi ki doğdun!",
          sentAt = day2Ms
        )
      )
    )
    assertEquals(1, sentRows.size)
    assertEquals("Elif Kaya", sentRows[0].personName)
    assertEquals(35, sentRows[0].stars)
    assertEquals("🎂", sentRows[0].emoji)
  }

  @Test
  fun testUnifiedTeacherGiftTrackingSummariesAndStudentDetails() {
    val engine = com.example.data.model.GiftEventEngine
    val s1 = com.example.data.model.Student(id = "s1", fullName = "Ali Yılmaz", gender = "Erkek", studentNumber = "1")
    val s2 = com.example.data.model.Student(id = "s2", fullName = "Ayşe Demir", gender = "Kız", studentNumber = "2")
    val s3 = com.example.data.model.Student(id = "s3", fullName = "Mehmet Kaya", gender = "Erkek", studentNumber = "3")
    val studentsById = mapOf(s1.id to s1, s2.id to s2, s3.id to s3)

    // 1) Multi-campaign summaries: active campaign first, then past campaigns by lastActivityAt desc
    val activeConfig = com.example.data.model.GiftEventConfig(
      campaignId = "camp_newyear",
      theme = com.example.data.model.GiftEventTheme.YILBASI,
      isEnabled = true,
      updatedAt = 3_000L
    )
    val claimNewYearS1 = com.example.data.model.GiftEventClaim(
      campaignId = "camp_newyear",
      studentId = s1.id,
      studentName = s1.fullName,
      eventLabel = "🎄 Yılbaşı Sürpriz Hediyesi",
      selectedBoxIndex = 1,
      wonStars = 20,
      openedAt = 3_100L,
      sharedAllocations = mapOf(s2.id to 12, s3.id to 8),
      sharedWishTags = mapOf(s2.id to "Mutlu yıllar!", s3.id to "Başarılar!"),
      lastSharedAt = 3_200L
    )
    val claimNewYearS2 = com.example.data.model.GiftEventClaim(
      campaignId = "camp_newyear",
      studentId = s2.id,
      studentName = s2.fullName,
      eventLabel = "🎄 Yılbaşı Sürpriz Hediyesi",
      selectedBoxIndex = 0,
      wonStars = 25,
      openedAt = 3_150L,
      sharedAllocations = mapOf(s1.id to 10),
      sharedWishTags = mapOf(s1.id to "İyi ki arkadaşımsın!"),
      lastSharedAt = 3_250L
    )
    val claimOldBayram = com.example.data.model.GiftEventClaim(
      campaignId = "camp_bayram",
      studentId = s1.id,
      studentName = s1.fullName,
      eventLabel = "🇹🇷 Milli Bayram Hediyesi",
      selectedBoxIndex = 2,
      wonStars = 30,
      openedAt = 2_000L,
      sharedAllocations = mapOf(s2.id to 30),
      lastSharedAt = 2_100L
    )
    val claimOlderKarne = com.example.data.model.GiftEventClaim(
      campaignId = "camp_karne",
      studentId = s3.id,
      studentName = s3.fullName,
      eventLabel = "🎓 Karne Hediyesi",
      selectedBoxIndex = 0,
      wonStars = 15,
      openedAt = 1_000L,
      sharedAllocations = emptyMap(),
      lastSharedAt = 0L
    )

    val summaries = engine.buildCampaignTrackSummaries(
      activeConfig = activeConfig,
      claimsByCampaignId = mapOf(
        "camp_karne" to listOf(claimOlderKarne),
        "camp_newyear" to listOf(claimNewYearS1, claimNewYearS2),
        "camp_bayram" to listOf(claimOldBayram)
      )
    )
    assertEquals(3, summaries.size)
    assertEquals("camp_newyear", summaries[0].campaignId)
    assertTrue(summaries[0].isActiveConfig)
    assertEquals(2, summaries[0].openedCount)
    assertEquals(1, summaries[0].completedCount)
    assertEquals(30, summaries[0].totalSharedStars)
    assertEquals("camp_bayram", summaries[1].campaignId)
    assertEquals("camp_karne", summaries[2].campaignId)

    // 2) Student campaign track detail (0 extra reads): box opening + sent & received with wishes
    val s1CampDetail = engine.buildStudentCampaignTrackDetail(
      student = s1,
      campaignLabel = "Yılbaşı Sürpriz Hediyesi",
      campaignEmoji = "🎄",
      campaignClaims = listOf(claimNewYearS1, claimNewYearS2),
      studentsById = studentsById
    )
    assertTrue(s1CampDetail.teacherGiftOpened)
    assertEquals(20, s1CampDetail.teacherGiftStars)
    assertEquals(2, s1CampDetail.sentItems.size)
    assertEquals(20, s1CampDetail.totalSentStars)
    assertEquals("Ayşe Demir", s1CampDetail.sentItems[0].counterpartName)
    assertEquals("Mutlu yıllar!", s1CampDetail.sentItems[0].wishNote)
    // Received: Teacher box (+20) + Ayşe (+10)
    assertEquals(2, s1CampDetail.receivedItems.size)
    assertEquals(30, s1CampDetail.totalReceivedAllStars)
    assertTrue(s1CampDetail.receivedItems[0].isFromTeacher)
    assertEquals("Ayşe Demir", s1CampDetail.receivedItems[1].counterpartName)
    assertEquals("İyi ki arkadaşımsın!", s1CampDetail.receivedItems[1].wishNote)

    // 3) Student birthday track detail: teacher birthday + received peer gifts + sent peer gifts
    val bdayEntry = com.example.data.model.BirthdayGiftEntry(
      studentId = s1.id,
      scheduledDateYmd = "2026-12-19",
      starCount = 100
    )
    val bdayClaim = com.example.data.model.BirthdayGiftClaim(
      id = "bday_s1_2026-12-19",
      studentId = s1.id,
      studentName = s1.fullName,
      scheduledDateYmd = "2026-12-19",
      awardedStars = 100,
      openedAt = 4_000L
    )
    val peerReceived = com.example.data.model.BirthdayPeerGiftRecord(
      id = "bdaypeer_2026-12-19_s1_from_s2",
      recipientId = s1.id,
      recipientName = s1.fullName,
      senderId = s2.id,
      senderName = s2.fullName,
      scheduledDateYmd = "2026-12-19",
      stars = 40,
      wishNote = "Nice mutlu yıllara!",
      sentAt = 4_500L
    )
    val peerSent = com.example.data.model.BirthdayPeerGiftRecord(
      id = "bdaypeer_2026-12-10_s3_from_s1",
      recipientId = s3.id,
      recipientName = s3.fullName,
      senderId = s1.id,
      senderName = s1.fullName,
      scheduledDateYmd = "2026-12-10",
      stars = 25,
      wishNote = "İyi ki doğdun Mehmet!",
      sentAt = 3_900L
    )
    val bdayDetail = engine.buildStudentBirthdayTrackDetail(
      student = s1,
      entry = bdayEntry,
      teacherClaim = bdayClaim,
      allPeerGifts = listOf(peerReceived, peerSent),
      studentsById = studentsById
    )
    assertTrue(bdayDetail.teacherGiftOpened)
    assertEquals(100, bdayDetail.teacherGiftStars)
    assertEquals(1, bdayDetail.sentItems.size)
    assertEquals(25, bdayDetail.totalSentStars)
    assertEquals("Mehmet Kaya", bdayDetail.sentItems[0].counterpartName)
    assertEquals("İyi ki doğdun Mehmet!", bdayDetail.sentItems[0].wishNote)
    assertEquals(2, bdayDetail.receivedItems.size)
    assertEquals(140, bdayDetail.totalReceivedAllStars)
    assertTrue(bdayDetail.receivedItems[0].isFromTeacher)
    assertEquals("Ayşe Demir", bdayDetail.receivedItems[1].counterpartName)
    assertEquals("Nice mutlu yıllara!", bdayDetail.receivedItems[1].wishNote)
  }

  @Test
  fun testOpticalSheetGeometryHomographyAndAnalytics() {
    // 1) Verify OpticalSheetGeometry for all presets + custom 40-question single subject + 5-choice exam
    val allTestExams = com.example.data.model.OpticalExamPreset.entries.map { preset ->
      com.example.data.model.OpticalExamDefinition.fromPreset(
        classId = "cls_opt",
        classRoom = null,
        preset = preset
      )
    } + listOf(
      com.example.data.model.OpticalExamDefinition(
        id = "opt_custom_40",
        classId = "cls_opt",
        title = "MATEMATİK 40 SORU",
        gradeBadge = "4. SINIF",
        subjects = listOf(com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 40)),
        choiceCount = 5,
        bookletCount = 4
      )
    )

    allTestExams.forEach { examDef ->
      val layout = com.example.util.OpticalSheetGeometry.computeLayout(examDef)
      assertEquals(4, layout.fiducials.size)
      if (layout.isHalfSheet) {
        assertTrue(layout.nameBubblesByCol.isEmpty())
      } else {
        assertEquals(com.example.util.OpticalSheetGeometry.NAME_COLS, layout.nameBubblesByCol.size)
      }
      assertEquals(com.example.util.OpticalSheetGeometry.OKUL_NO_DIGITS, layout.okulNoBubblesByDigit.size)
      assertEquals(examDef.bookletCount, layout.bookletBubbles.size)

      val bySubject = layout.allQuestionRowsBySubject()
      var totalRows = 0
      examDef.subjects.forEach { subj ->
        val rows = bySubject[subj.id].orEmpty()
        assertEquals("Subject ${subj.id} row count mismatch", subj.questionCount, rows.size)
        val uniqueIndices = rows.map { it.questionIndex }.toSet()
        assertEquals(subj.questionCount, uniqueIndices.size)
        rows.forEach { row ->
          assertEquals(examDef.choiceCount, row.bubbles.size)
          row.bubbles.forEach { b ->
            assertTrue("Bubble u out of frame: ${b.u}", b.u in 0.01f..0.99f)
            assertTrue("Bubble v out of frame: ${b.v}", b.v in 0.01f..0.99f)
          }
        }
        totalRows += rows.size
      }
      assertEquals(examDef.totalQuestions, totalRows)
    }

    // QR encode/decode round-trip
    val qrRaw = com.example.util.OpticalSheetGeometry.encodeFormQrPayload(
      examId = "opt_2026_1",
      studentId = "stu_42",
      studentNumber = "1042"
    )
    val decodedQr = com.example.util.OpticalSheetGeometry.decodeFormQrPayload(qrRaw)
    assertNotNull(decodedQr)
    assertEquals("opt_2026_1", decodedQr!!.examId)
    assertEquals("stu_42", decodedQr.studentId)
    assertEquals("1042", decodedQr.studentNumber)

    // 2) Verify 8-DOF ProjectiveHomography exactness on a tilted perspective quad
    val tl = com.example.util.OpticalOmrScannerEngine.Point2F(120f, 80f)
    val tr = com.example.util.OpticalOmrScannerEngine.Point2F(980f, 115f)
    val bl = com.example.util.OpticalOmrScannerEngine.Point2F(60f, 1460f)
    val br = com.example.util.OpticalOmrScannerEngine.Point2F(1040f, 1410f)
    val homography = com.example.util.OpticalOmrScannerEngine.ProjectiveHomography.fromUnitSquareToQuad(
      tl, tr, bl, br
    )
    assertNotNull(homography)
    val mTl = homography!!.map(0f, 0f)
    val mTr = homography.map(1f, 0f)
    val mBl = homography.map(0f, 1f)
    val mBr = homography.map(1f, 1f)
    assertEquals(tl.x, mTl.x, 0.05f)
    assertEquals(tl.y, mTl.y, 0.05f)
    assertEquals(tr.x, mTr.x, 0.05f)
    assertEquals(tr.y, mTr.y, 0.05f)
    assertEquals(bl.x, mBl.x, 0.05f)
    assertEquals(bl.y, mBl.y, 0.05f)
    assertEquals(br.x, mBr.x, 0.05f)
    assertEquals(br.y, mBr.y, 0.05f)
    val center = homography.map(0.5f, 0.5f)
    assertTrue(center.x in 450f..650f)
    assertTrue(center.y in 650f..850f)

    // 3) Verify OpticalExamAnalyticsEngine with multi-section, A/B booklets, 3Y 1D penalty & double-mark
    val exam = com.example.data.model.OpticalExamDefinition(
      id = "opt_eval_test",
      classId = "cls_4",
      title = "4. Sınıf Deneme 1",
      gradeBadge = "4. SINIF",
      subjects = listOf(
        com.example.data.model.OpticalSubjectConfig("tur", "TÜRKÇE", 4),
        com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 4)
      ),
      choiceCount = 4,
      bookletCount = 2,
      penaltyRule = com.example.data.model.OpticalPenaltyRule.THREE_FOR_ONE,
      answerKeysByBooklet = mapOf(
        "A" to mapOf(
          "tur" to listOf("A", "B", "C", "D"),
          "mat" to listOf("D", "C", "B", "A")
        ),
        "B" to mapOf(
          "tur" to listOf("D", "C", "B", "A"),
          "mat" to listOf("A", "B", "C", "D")
        )
      )
    )

    // Student 1 (4/A, Booklet A): 8/8 correct -> Net 8.0, Score 100.0
    val r1 = com.example.data.model.OpticalStudentScanResult(
      id = "res_1",
      examId = exam.id,
      classId = exam.classId,
      studentId = "s1",
      studentName = "Ali Yılmaz",
      studentNumber = "101",
      gradeSectionLabel = "4/A",
      booklet = "A",
      answersBySubject = mapOf(
        "tur" to listOf("A", "B", "C", "D"),
        "mat" to listOf("D", "C", "B", "A")
      )
    )
    // Student 2 (4/B, Booklet B): 4 correct, 3 wrong (1 is double-mark '*'), 1 blank -> 4 - 3/3 = 3.0 net, 37.5 score
    val r2 = com.example.data.model.OpticalStudentScanResult(
      id = "res_2",
      examId = exam.id,
      classId = exam.classId,
      studentId = "s2",
      studentName = "Zeynep Demir",
      studentNumber = "205",
      gradeSectionLabel = "4/B",
      booklet = "B",
      answersBySubject = mapOf(
        "tur" to listOf("D", "C", "A", "*"), // 2C, 2W (1 double)
        "mat" to listOf("A", "B", "", "B")   // 2C, 1W, 1B
      )
    )
    // Student 3 (4/A, Booklet A): ties with Student 1 (8/8)
    val r3 = com.example.data.model.OpticalStudentScanResult(
      id = "res_3",
      examId = exam.id,
      classId = exam.classId,
      studentId = "s3",
      studentName = "Ece Kaya",
      studentNumber = "102",
      gradeSectionLabel = "4/A",
      booklet = "A",
      answersBySubject = mapOf(
        "tur" to listOf("A", "B", "C", "D"),
        "mat" to listOf("D", "C", "B", "A")
      )
    )

    val report = com.example.data.model.OpticalExamAnalyticsEngine.evaluateClass(exam, listOf(r1, r2, r3))
    assertEquals(3, report.participantCount)
    assertEquals(100.0, report.highestScore100, 0.01)
    assertEquals(37.5, report.lowestScore100, 0.01)
    assertEquals(2, report.sectionSummaries.size)
    assertEquals("4/A", report.sectionSummaries[0].sectionLabel)
    assertEquals(100.0, report.sectionSummaries[0].avgScore100, 0.01)
    assertEquals("4/B", report.sectionSummaries[1].sectionLabel)
    assertEquals(37.5, report.sectionSummaries[1].avgScore100, 0.01)

    // Ranking: r1 & r3 tied at rank 1, r2 at rank 3
    val evalR1 = report.evaluations.first { it.result.studentId == "s1" }
    val evalR3 = report.evaluations.first { it.result.studentId == "s3" }
    val evalR2 = report.evaluations.first { it.result.studentId == "s2" }
    assertEquals(1, evalR1.classRank)
    assertEquals(1, evalR3.classRank)
    assertEquals(3, evalR2.classRank)
    assertEquals(4, evalR2.totalCorrect)
    assertEquals(3, evalR2.totalWrong)
    assertEquals(1, evalR2.totalBlank)
    assertEquals(1, evalR2.totalInvalidDouble)
    assertEquals(3.0, evalR2.totalNet, 0.01)
    assertEquals(37.5, evalR2.score100, 0.01)

    // Item analysis & section filter
    assertEquals(8, report.itemAnalyses.size)
    assertTrue(report.hardestQuestions.isNotEmpty())
    val only4B = com.example.data.model.OpticalExamAnalyticsEngine.evaluateClass(exam, listOf(r1, r2, r3), sectionFilter = "4/B")
    assertEquals(1, only4B.participantCount)
    assertEquals("s2", only4B.evaluations[0].result.studentId)
  }

  @Test
  fun testOpticalBubbleNamePreservesSurnameWithProgressiveInitials() {
    val engine = com.example.data.model.OpticalExamAnalyticsEngine

    // 1) Fits completely within 20 cols -> kept in full
    assertEquals("ALİ YILMAZ", engine.normalizeForTurkishBubbleName("Ali Yılmaz", 20))
    assertEquals("ZEYNEP SUDE YILMAZ", engine.normalizeForTurkishBubbleName("Zeynep Sude Yılmaz", 20))

    // 2) 3 names where abbreviating ONLY 1st name to initial makes it fit (exact 20 chars)
    assertEquals(
      "M MUSTAFA YILMAZOĞLU",
      engine.normalizeForTurkishBubbleName("Muhammed Mustafa Yılmazoğlu", 20)
    )

    // 3) 3 names where 1st initial still overflows -> 2nd name also becomes initial, spaces preserved, full surname kept
    assertEquals(
      "M A KAHRAMANOĞLU",
      engine.normalizeForTurkishBubbleName("Muhammed Abdurrahman Kahramanoğlu", 20)
    )

    // 4) 4 names -> progressively initials 1st and 2nd until it fits with spaces
    assertEquals(
      "A M CAN KARAKOYUNLU",
      engine.normalizeForTurkishBubbleName("Ahmet Mehmet Can Karakoyunlu", 20)
    )
    assertEquals(
      "A M C KAHRAMANOĞLU",
      engine.normalizeForTurkishBubbleName("Ahmet Mehmet Cemalettin Kahramanoğlu", 20)
    )

    // 5) 2 names with long first name + long surname -> 1st initial + space + full surname
    assertEquals(
      "A YILMAZOĞULLARI",
      engine.normalizeForTurkishBubbleName("Abdurrahman Yılmazoğulları", 20)
    )

    // 6) Circumflex Turkish characters mapped cleanly
    assertEquals(
      "K H ŞAHİNOĞULLARI",
      engine.normalizeForTurkishBubbleName("Kâmil Hâlil Şahinoğulları", 20)
    )

    // 7) Extreme 17-char surname + 3 given names -> keeps surname 100% intact with space-separated initial
    val extreme = engine.normalizeForTurkishBubbleName("Ahmet Mehmet Can KAHRAMANOĞULLARIN", 20)
    assertTrue("Must fit within 20 cols: $extreme (${extreme.length})", extreme.length <= 20)
    assertTrue("Surname must stay intact: $extreme", extreme.endsWith("KAHRAMANOĞULLARIN"))
    assertEquals("A KAHRAMANOĞULLARIN", extreme)
  }

  @Test
  fun testOpticalHalfSheetTwoUpGeometryAndPagination() {
    val miniExams = listOf(
      com.example.data.model.OpticalExamDefinition.fromPreset("c1", null, com.example.data.model.OpticalExamPreset.MINI_SINGLE_20),
      com.example.data.model.OpticalExamDefinition.fromPreset("c1", null, com.example.data.model.OpticalExamPreset.MINI_SINGLE_40),
      com.example.data.model.OpticalExamDefinition.fromPreset("c1", null, com.example.data.model.OpticalExamPreset.MINI_MIXED_40),
      com.example.data.model.OpticalExamDefinition(
        id = "mini_10",
        classId = "c1",
        title = "10 Soruluk Kısa Sınav",
        subjects = listOf(com.example.data.model.OpticalSubjectConfig("fen", "FEN", 10)),
        choiceCount = 3,
        bookletCount = 1,
        layoutType = com.example.data.model.OpticalSheetLayoutType.HALF_A5_TWO_UP
      ),
      com.example.data.model.OpticalExamDefinition(
        id = "mini_30_5choice",
        classId = "c1",
        title = "30 Soruluk 5 Şıklı Mini Test",
        subjects = listOf(com.example.data.model.OpticalSubjectConfig("tur", "TÜRKÇE", 30)),
        choiceCount = 5,
        bookletCount = 4,
        layoutType = com.example.data.model.OpticalSheetLayoutType.HALF_A5_TWO_UP
      ),
      com.example.data.model.OpticalExamDefinition(
        id = "mini_2x20",
        classId = "c1",
        title = "2 Ders × 20 Soru Mini",
        subjects = listOf(
          com.example.data.model.OpticalSubjectConfig("tur", "TÜRKÇE", 20),
          com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 20)
        ),
        choiceCount = 4,
        bookletCount = 2,
        layoutType = com.example.data.model.OpticalSheetLayoutType.HALF_A5_TWO_UP
      )
    )

    miniExams.forEach { ex ->
      val layout = com.example.util.OpticalSheetGeometry.computeLayout(ex)
      assertTrue(layout.isHalfSheet)
      assertEquals(com.example.util.OpticalSheetGeometry.HALF_PAGE_H, layout.sheetHeight, 0.01f)
      assertEquals(com.example.util.OpticalSheetGeometry.HALF_FRAME_W, layout.frameW, 0.01f)
      assertEquals(com.example.util.OpticalSheetGeometry.HALF_FRAME_H, layout.frameH, 0.01f)
      assertTrue(layout.nameBubblesByCol.isEmpty())
      assertTrue(layout.gradeBubbles.isEmpty())
      assertTrue(layout.sectionBubbles.isEmpty())
      assertEquals(4, layout.okulNoBubblesByDigit.size)
      assertEquals(ex.bookletCount, layout.bookletBubbles.size)

      // All identity bubbles strictly inside [0,1] normalized half-sheet frame
      layout.okulNoBubblesByDigit.flatten().forEach { b ->
        assertTrue("OkulNo u out of bounds: ${b.u}", b.u in 0.01f..0.99f)
        assertTrue("OkulNo v out of bounds: ${b.v}", b.v in 0.01f..0.99f)
      }
      layout.bookletBubbles.forEach { b ->
        assertTrue("Booklet u out of bounds: ${b.u}", b.u in 0.01f..0.99f)
        assertTrue("Booklet v out of bounds: ${b.v}", b.v in 0.01f..0.99f)
      }

      // Exact question count & normalized answer bubble coordinates
      val bySubj = layout.allQuestionRowsBySubject()
      var total = 0
      ex.subjects.forEach { s ->
        val rows = bySubj[s.id].orEmpty()
        assertEquals(s.questionCount, rows.size)
        assertEquals(s.questionCount, rows.map { it.questionIndex }.toSet().size)
        rows.forEach { r ->
          assertEquals(ex.choiceCount, r.bubbles.size)
          r.bubbles.forEach { b ->
            assertTrue("Answer u out of bounds: ${b.u}", b.u in 0.01f..0.99f)
            assertTrue("Answer v out of bounds: ${b.v}", b.v in 0.01f..0.99f)
          }
        }
        total += rows.size
      }
      assertEquals(ex.totalQuestions, total)
    }

    // Verify 2-students-per-A4 pagination & spare blank half for odd student count
    val students = (1..5).map { i ->
      com.example.data.model.Student(
        id = "st_$i",
        fullName = "Öğrenci $i",
        studentNumber = "${100 + i}",
        gender = "Erkek"
      )
    }
    val blankPairs = com.example.util.OpticalSheetPdfGenerator.buildTwoUpPairs(
      students, com.example.data.model.OpticalFormPrintMode.BLANK
    )
    assertEquals(1, blankPairs.size)
    assertNull(blankPairs[0].first)
    assertNull(blankPairs[0].second)

    val oddPairs = com.example.util.OpticalSheetPdfGenerator.buildTwoUpPairs(
      students, com.example.data.model.OpticalFormPrintMode.PREFILLED_BUBBLED
    )
    assertEquals(3, oddPairs.size)
    assertEquals("st_1", oddPairs[0].first?.id)
    assertEquals("st_2", oddPairs[0].second?.id)
    assertEquals("st_3", oddPairs[1].first?.id)
    assertEquals("st_4", oddPairs[1].second?.id)
    assertEquals("st_5", oddPairs[2].first?.id)
    assertNull("Odd last bottom half must be spare blank", oddPairs[2].second)

    val miniExam = miniExams.first()
    assertEquals(1, miniExam.requiredA4PageCount(30, com.example.data.model.OpticalFormPrintMode.BLANK))
    assertEquals(15, miniExam.requiredA4PageCount(30, com.example.data.model.OpticalFormPrintMode.PREFILLED_BUBBLED))
    assertEquals(13, miniExam.requiredA4PageCount(25, com.example.data.model.OpticalFormPrintMode.PREFILLED_TEXT_ONLY))
  }

  @Test
  fun testDailyQuizDuplicateSubmissionConflictPreservesFirstSubmission() {
    val motherSubmission = com.example.data.model.DailyQuizSubmission(
      id = "quiz_2025_12_18_omer1",
      quizId = "quiz_2025_12_18",
      classId = "class_1",
      publishDateKey = "2025-12-18",
      studentId = "omer1",
      studentName = "Ömer Yılmaz",
      studentNumber = "12",
      submittedByParentEmail = "anne@example.com",
      submittedByParentName = "Ayşe Yılmaz",
      correctCount = 5,
      wrongCount = 0,
      totalQuestions = 5,
      questionStarsEarned = 5,
      bonusStarsEarned = 2,
      totalStarsEarned = 7,
      isLateSubmission = false,
      completedAt = 1766050000000L
    )

    // Scenario 1: Second parent's phone has empty local cache, but cloud already has mother's submission
    val cloudConflict = com.example.util.DailyQuizPersistenceHelper.resolveSubmissionConflict(
      submissionId = "quiz_2025_12_18_omer1",
      localSubmissions = emptyList(),
      cloudExisting = motherSubmission
    )
    assertTrue(cloudConflict.isDuplicate)
    assertEquals(motherSubmission, cloudConflict.authoritativeSubmission)

    val dupResult = com.example.util.DailyQuizPersistenceHelper.buildDuplicateSubmissionResult(motherSubmission)
    assertTrue(dupResult.success)
    assertTrue(dupResult.alreadySubmitted)
    assertEquals(5, dupResult.submission?.correctCount)
    assertEquals(0, dupResult.submission?.wrongCount)
    assertEquals(7, dupResult.awardedStars)
    assertTrue(dupResult.message.contains("Ayşe Yılmaz"))
    assertTrue(dupResult.message.contains("5 Doğru / 0 Yanlış"))

    // Scenario 2: Even if a different wrong local submission somehow existed, cloud submission stays authoritative
    val wrongLocalSubmission = motherSubmission.copy(
      submittedByParentEmail = "baba@example.com",
      submittedByParentName = "Mehmet Yılmaz",
      correctCount = 1,
      wrongCount = 4,
      questionStarsEarned = 1,
      bonusStarsEarned = 0,
      totalStarsEarned = 1
    )
    val cloudBeatsLocal = com.example.util.DailyQuizPersistenceHelper.resolveSubmissionConflict(
      submissionId = "quiz_2025_12_18_omer1",
      localSubmissions = listOf(wrongLocalSubmission),
      cloudExisting = motherSubmission
    )
    assertTrue(cloudBeatsLocal.isDuplicate)
    assertEquals("anne@example.com", cloudBeatsLocal.authoritativeSubmission?.submittedByParentEmail)
    assertEquals(5, cloudBeatsLocal.authoritativeSubmission?.correctCount)

    // Scenario 3: Fresh quiz not yet solved locally or in cloud -> allowed
    val noConflict = com.example.util.DailyQuizPersistenceHelper.resolveSubmissionConflict(
      submissionId = "quiz_2025_12_19_omer1",
      localSubmissions = listOf(motherSubmission),
      cloudExisting = null
    )
    assertFalse(noConflict.isDuplicate)
    assertNull(noConflict.authoritativeSubmission)
  }

  @Test
  fun testComputeMissingBirthdayGiftStarRecordsRecoversMissingPeersAndRespectsDeletions() {
    val classId = "class_4d"
    val ymd = "2026-12-21"
    val bdayStudent = com.example.data.model.Student(id = "std_bday", studentNumber = "10", fullName = "Elif Kaya", gender = "Kız")
    val friend1 = com.example.data.model.Student(id = "std_f1", studentNumber = "1", fullName = "Ali Yılmaz", gender = "Erkek")
    val friend2 = com.example.data.model.Student(id = "std_f2", studentNumber = "2", fullName = "Ayşe Demir", gender = "Kız")
    val friend3 = com.example.data.model.Student(id = "std_f3", studentNumber = "3", fullName = "Mehmet Çelik", gender = "Erkek")
    val friend4 = com.example.data.model.Student(id = "std_f4", studentNumber = "4", fullName = "Zeynep Ak", gender = "Kız")
    val studentsById = listOf(bdayStudent, friend1, friend2, friend3, friend4).associateBy { it.id }

    val teacherClaim = com.example.data.model.BirthdayGiftClaim(
      id = com.example.data.model.GiftEventEngine.birthdayClaimDocId(bdayStudent.id, ymd),
      studentId = bdayStudent.id,
      studentName = bdayStudent.fullName,
      scheduledDateYmd = ymd,
      awardedStars = 100,
      openedAt = 1_000L
    )
    val peer1 = com.example.data.model.BirthdayPeerGiftRecord(
      id = com.example.data.model.GiftEventEngine.birthdayPeerClaimDocId(ymd, bdayStudent.id, friend1.id),
      recipientId = bdayStudent.id,
      recipientName = bdayStudent.fullName,
      senderId = friend1.id,
      senderName = friend1.fullName,
      scheduledDateYmd = ymd,
      stars = 20,
      wishNote = "İyi ki doğdun!",
      sentAt = 2_000L
    )
    val peer2 = com.example.data.model.BirthdayPeerGiftRecord(
      id = com.example.data.model.GiftEventEngine.birthdayPeerClaimDocId(ymd, bdayStudent.id, friend2.id),
      recipientId = bdayStudent.id,
      recipientName = "Öğrenci", // Old parent APK sent placeholder name; roster must supply real name
      senderId = friend2.id,
      senderName = friend2.fullName,
      scheduledDateYmd = ymd,
      stars = 15,
      wishNote = "Mutlu yıllar!",
      sentAt = 3_000L
    )
    val peer3 = com.example.data.model.BirthdayPeerGiftRecord(
      id = com.example.data.model.GiftEventEngine.birthdayPeerClaimDocId(ymd, bdayStudent.id, friend3.id),
      recipientId = bdayStudent.id,
      recipientName = bdayStudent.fullName,
      senderId = friend3.id,
      senderName = friend3.fullName,
      scheduledDateYmd = ymd,
      stars = 10,
      wishNote = "Nice yaşlara!",
      sentAt = 4_000L
    )
    val peer4 = com.example.data.model.BirthdayPeerGiftRecord(
      id = com.example.data.model.GiftEventEngine.birthdayPeerClaimDocId(ymd, bdayStudent.id, friend4.id),
      recipientId = bdayStudent.id,
      recipientName = bdayStudent.fullName,
      senderId = friend4.id,
      senderName = friend4.fullName,
      scheduledDateYmd = ymd,
      stars = 5,
      wishNote = "Tebrikler",
      sentAt = 5_000L
    )

    val tracking = com.example.data.model.TeacherGiftTrackingSnapshot(
      birthdayClaims = listOf(teacherClaim),
      birthdayPeerGifts = listOf(peer1, peer2, peer3, peer4)
    )

    val teacherStarId = com.example.data.model.GiftEventEngine.birthdayStarRecordId(bdayStudent.id, ymd)
    val peer1CreditId = com.example.data.model.GiftEventEngine.birthdayPeerRecipientStarId(ymd, bdayStudent.id, friend1.id)
    val peer1DebitId = com.example.data.model.GiftEventEngine.birthdayPeerSenderSpendStarId(ymd, bdayStudent.id, friend1.id)
    val peer4CreditId = com.example.data.model.GiftEventEngine.birthdayPeerRecipientStarId(ymd, bdayStudent.id, friend4.id)
    val peer4DebitId = com.example.data.model.GiftEventEngine.birthdayPeerSenderSpendStarId(ymd, bdayStudent.id, friend4.id)

    val existingIds = setOf(teacherStarId, peer1CreditId, peer1DebitId, peer4DebitId)
    val manuallyDeletedIds = setOf(peer4CreditId)

    val missing = com.example.data.repository.BirthdayGiftPersistenceHelper.computeMissingBirthdayGiftStarRecords(
      classId = classId,
      trackingSnapshot = tracking,
      existingStarIds = existingIds,
      studentsById = studentsById,
      manuallyDeletedIds = manuallyDeletedIds
    )

    // Only peer2 (credit+debit) and peer3 (credit+debit) should be recovered = 4 records
    assertEquals(4, missing.size)
    val missingById = missing.associateBy { it.id }

    val peer2CreditId = com.example.data.model.GiftEventEngine.birthdayPeerRecipientStarId(ymd, bdayStudent.id, friend2.id)
    val peer2DebitId = com.example.data.model.GiftEventEngine.birthdayPeerSenderSpendStarId(ymd, bdayStudent.id, friend2.id)
    val peer3CreditId = com.example.data.model.GiftEventEngine.birthdayPeerRecipientStarId(ymd, bdayStudent.id, friend3.id)
    val peer3DebitId = com.example.data.model.GiftEventEngine.birthdayPeerSenderSpendStarId(ymd, bdayStudent.id, friend3.id)

    assertEquals(15, missingById[peer2CreditId]?.starCount)
    assertEquals("Elif Kaya", missingById[peer2CreditId]?.studentName)
    assertTrue(missingById[peer2CreditId]?.note?.contains("Ayşe Demir") == true)
    assertEquals(-15, missingById[peer2DebitId]?.starCount)
    assertEquals(friend2.id, missingById[peer2DebitId]?.studentId)

    assertEquals(10, missingById[peer3CreditId]?.starCount)
    assertTrue(missingById[peer3CreditId]?.note?.contains("Mehmet Çelik") == true)
    assertEquals(-10, missingById[peer3DebitId]?.starCount)

    // Teacher reward, friend1, and manually deleted friend4 credit must NOT be included
    assertFalse(missingById.containsKey(teacherStarId))
    assertFalse(missingById.containsKey(peer1CreditId))
    assertFalse(missingById.containsKey(peer4CreditId))

    // Chronological descending order (peer3 ts=4000 before peer2 ts=3000)
    assertEquals(4_000L, missing.first().timestamp)
    assertEquals(3_000L, missing.last().timestamp)

    // Re-running after recovery is 100% idempotent (0 records)
    val secondPass = com.example.data.repository.BirthdayGiftPersistenceHelper.computeMissingBirthdayGiftStarRecords(
      classId = classId,
      trackingSnapshot = tracking,
      existingStarIds = existingIds + missing.map { it.id },
      studentsById = studentsById,
      manuallyDeletedIds = manuallyDeletedIds
    )
    assertTrue(secondPass.isEmpty())
  }

  @Test
  fun testBirthdayStarReconcileResultFeedbackAndTrimmedIdMatching() {
    val recoveredMsg = com.example.data.repository.BirthdayGiftPersistenceHelper
      .BirthdayStarReconcileResult(recoveredCount = 9)
      .buildUserFeedbackMessage()
    assertTrue(recoveredMsg.contains("9"))

    val syncedMsg = com.example.data.repository.BirthdayGiftPersistenceHelper
      .BirthdayStarReconcileResult(syncedFromCloudCount = 4)
      .buildUserFeedbackMessage()
    assertTrue(syncedMsg.contains("4"))

    val errorMsg = com.example.data.repository.BirthdayGiftPersistenceHelper
      .BirthdayStarReconcileResult(failedCount = 2, errorMessage = "Ağ hatası")
      .buildUserFeedbackMessage()
    assertTrue(errorMsg.contains("Ağ hatası"))

    val okMsg = com.example.data.repository.BirthdayGiftPersistenceHelper
      .BirthdayStarReconcileResult(alreadyPresentCount = 11)
      .buildUserFeedbackMessage()
    assertTrue(okMsg.contains("mevcut"))

    val bdayStudent = com.example.data.model.Student(id = "st_metin", studentNumber = "5", fullName = "METİN BARIŞ DUMAN", gender = "Erkek")
    val senderStudent = com.example.data.model.Student(id = "st_zehra", studentNumber = "12", fullName = "ZEHRA CEYLAN", gender = "Kız")
    val tracking = com.example.data.model.TeacherGiftTrackingSnapshot(
      birthdayPeerGifts = listOf(
        com.example.data.model.BirthdayPeerGiftRecord(
          id = "bdaypeer_2026-12-21_st_metin_from_st_zehra",
          recipientId = " st_metin ",
          recipientName = "METİN BARIŞ DUMAN",
          senderId = " st_zehra ",
          senderName = "ZEHRA CEYLAN",
          scheduledDateYmd = " 2026-12-21 ",
          stars = 5,
          wishNote = "İyi ki doğdun!",
          sentAt = 10_000L
        )
      )
    )
    val missing = com.example.data.repository.BirthdayGiftPersistenceHelper.computeMissingBirthdayGiftStarRecords(
      classId = "class_trim_test",
      trackingSnapshot = tracking,
      existingStarIds = emptySet(),
      studentsById = mapOf("st_metin" to bdayStudent, "st_zehra" to senderStudent)
    )
    assertEquals(2, missing.size)
    assertTrue(missing.any { it.studentId == "st_metin" && it.starCount == 5 })
    assertTrue(missing.any { it.studentId == "st_zehra" && it.starCount == -5 })
  }

  @Test
  fun testDeltaStarsSyncAndMerge() {
    val dayMs = 24L * 60L * 60_000L
    val nowMs = 1_797_900_000_000L

    // Without local cache or sync timestamp -> full sync (null)
    assertNull(
      com.example.data.repository.StarRewardPersistenceHelper.computeDeltaStarsSinceMs(
        hasLocalCache = false,
        lastFullSyncAtMs = nowMs - 10_000L,
        watermarkMs = nowMs - 5_000L,
        nowMs = nowMs
      )
    )
    assertNull(
      com.example.data.repository.StarRewardPersistenceHelper.computeDeltaStarsSinceMs(
        hasLocalCache = true,
        lastFullSyncAtMs = 0L,
        watermarkMs = nowMs - 5_000L,
        nowMs = nowMs
      )
    )
    // Expired (> 7 days) -> full sync (null)
    assertNull(
      com.example.data.repository.StarRewardPersistenceHelper.computeDeltaStarsSinceMs(
        hasLocalCache = true,
        lastFullSyncAtMs = nowMs - (8L * dayMs),
        watermarkMs = nowMs - 5_000L,
        nowMs = nowMs
      )
    )
    // Valid local cache within 7 days -> watermark - 24h overlap
    val watermark = nowMs - 60_000L
    val deltaSince = com.example.data.repository.StarRewardPersistenceHelper.computeDeltaStarsSinceMs(
      hasLocalCache = true,
      lastFullSyncAtMs = nowMs - (2L * dayMs),
      watermarkMs = watermark,
      nowMs = nowMs
    )
    assertEquals(watermark - dayMs, deltaSince)

    val oldRec = com.example.data.model.StarRewardRecord(
      id = "star_old",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "cat1",
      categoryName = "Ödev",
      starCount = 5,
      note = "",
      timestamp = deltaSince!! - 10_000L
    )
    val staleWindowRec = com.example.data.model.StarRewardRecord(
      id = "star_deleted_on_server",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "cat1",
      categoryName = "Ödev",
      starCount = 3,
      note = "",
      timestamp = deltaSince + 10_000L
    )
    val cloudNewRec = com.example.data.model.StarRewardRecord(
      id = "star_new_cloud",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "cat_hediye_etkinligi",
      categoryName = "🎂 Arkadaştan Doğum Günü Hediyesi",
      starCount = 10,
      note = "",
      timestamp = deltaSince + 50_000L
    )
    val pendingOutboxRec = com.example.data.model.StarRewardRecord(
      id = "star_pending_outbox",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "cat1",
      categoryName = "Okuma",
      starCount = 2,
      note = "",
      timestamp = deltaSince + 60_000L
    )
    val manuallyDeletedRec = com.example.data.model.StarRewardRecord(
      id = "star_manual_del",
      classId = "c1",
      studentId = "s1",
      studentName = "Ali",
      studentNumber = "1",
      categoryId = "cat1",
      categoryName = "Silinen",
      starCount = 4,
      note = "",
      timestamp = deltaSince + 20_000L
    )

    val (merged, confirmedIds) = com.example.data.repository.StarRewardPersistenceHelper.mergeDeltaCloudStars(
      localRecords = listOf(oldRec, staleWindowRec),
      outboxRecords = listOf(cloudNewRec, pendingOutboxRec),
      deltaCloudRecords = listOf(cloudNewRec, manuallyDeletedRec),
      deltaSinceMs = deltaSince,
      isFromCache = false,
      manuallyDeletedIds = setOf("star_manual_del")
    )

    assertEquals(setOf("star_new_cloud"), confirmedIds)
    assertEquals(listOf("star_pending_outbox", "star_new_cloud", "star_old"), merged.map { it.id })
  }

  @Test
  fun testBuildReceivedGiftStarsFromClaimsAndQuotaFeedback() {
    val classId = "class_gift_hist"
    val studentId = "st_metin"
    val bdayClaim = com.example.data.model.BirthdayGiftClaim(
      id = "bday_st_metin_2026-12-21",
      studentId = studentId,
      studentName = "METİN BARIŞ DUMAN",
      scheduledDateYmd = "2026-12-21",
      awardedStars = 100,
      openedAt = 1_000L
    )
    val peerGift = com.example.data.model.BirthdayPeerGiftRecord(
      id = "bdaypeer_2026-12-21_st_metin_from_st_aras",
      recipientId = studentId,
      recipientName = "METİN BARIŞ DUMAN",
      senderId = "st_aras",
      senderName = "ARAS GÖKKAYA",
      scheduledDateYmd = "2026-12-21",
      stars = 10,
      wishNote = "İyi ki doğdun!",
      sentAt = 2_000L
    )
    val campaignClaim = com.example.data.model.GiftEventClaim(
      campaignId = "camp_yilbasi",
      studentId = studentId,
      studentName = "METİN BARIŞ DUMAN",
      selectedBoxIndex = 0,
      wonStars = 25,
      openedAt = 500L,
      eventLabel = "🎄 Yılbaşı Hediyesi"
    )
    val existingCampaignPeer = com.example.data.model.StarRewardRecord(
      id = "giftshare_camp_yilbasi_st_zehra_to_st_metin_b1",
      classId = classId,
      studentId = studentId,
      studentName = "METİN BARIŞ DUMAN",
      studentNumber = "5",
      categoryId = com.example.data.model.GiftEventEngine.GIFT_CATEGORY_ID,
      categoryName = "🎄 Arkadaştan Yılbaşı Hediyesi",
      starCount = 5,
      note = "🎁 ZEHRA CEYLAN'dan sana Yılbaşı Hediyesi",
      timestamp = 1_500L
    )
    val nonGiftHomework = com.example.data.model.StarRewardRecord(
      id = "hw_1",
      classId = classId,
      studentId = studentId,
      studentName = "METİN BARIŞ DUMAN",
      studentNumber = "5",
      categoryId = "cat_odev",
      categoryName = "Ödev",
      starCount = 10,
      note = "",
      timestamp = 3_000L
    )

    val result = com.example.data.repository.BirthdayGiftPersistenceHelper.buildReceivedGiftStarsFromClaims(
      classId = classId,
      studentId = studentId,
      birthdayClaims = listOf(bdayClaim),
      receivedBirthdayPeers = listOf(peerGift),
      campaignClaims = listOf(campaignClaim),
      existingReceivedRecords = listOf(existingCampaignPeer),
      summaryRecentStars = listOf(nonGiftHomework)
    )

    assertEquals(4, result.size)
    assertEquals(listOf(2_000L, 1_500L, 1_000L, 500L), result.map { it.timestamp })
    assertEquals(140, result.sumOf { it.starCount })
    assertFalse(result.any { it.id == "hw_1" })

    val quotaMsg = com.example.data.repository.BirthdayGiftPersistenceHelper
      .BirthdayStarReconcileResult(failedCount = 9, errorMessage = "Günlük kullanım kotası doldu")
      .buildUserFeedbackMessage()
    assertTrue(quotaMsg.contains("kota", ignoreCase = true))
    assertTrue(quotaMsg.contains("kaybolmadı", ignoreCase = true))
  }

  @Test
  fun testOpticalExamDeleteTombstoneAndMerge() {
    val examDeletedInLocal = com.example.data.model.OpticalExamDefinition(
      id = "opt_deleted",
      classId = "c1",
      title = "Silinen Deneme",
      updatedAt = 2_000L
    )
    val examLocalOnly = com.example.data.model.OpticalExamDefinition(
      id = "opt_local_new",
      classId = "c1",
      title = "Yeni Yerel Deneme",
      updatedAt = 5_000L
    )
    val examSharedOld = com.example.data.model.OpticalExamDefinition(
      id = "opt_shared",
      classId = "c1",
      title = "Eski Başlık",
      updatedAt = 1_000L
    )
    val examSharedNewerRemote = examSharedOld.copy(
      title = "Güncel Bulut Başlığı",
      updatedAt = 4_000L
    )

    val merged = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalExams(
      local = listOf(examLocalOnly, examSharedOld),
      remote = listOf(examDeletedInLocal, examSharedNewerRemote),
      deletedIds = setOf("opt_deleted")
    )

    assertEquals(listOf("opt_local_new", "opt_shared"), merged.map { it.id })
    assertEquals("Güncel Bulut Başlığı", merged.first { it.id == "opt_shared" }.title)
    assertFalse(merged.any { it.id == "opt_deleted" })
  }

  @Test
  fun testOpticalFreeAngleFiducialDetectionAndLumaStrideRotation() {
    fun drawBullseye(gray: IntArray, w: Int, h: Int, cx: Int, cy: Int, outerHalf: Int) {
      val midHalf = (outerHalf * 0.64f).toInt().coerceAtLeast(2)
      val innerHalf = (outerHalf * 0.32f).toInt().coerceAtLeast(1)
      // White paper margin around marker
      for (dy in -(outerHalf + 6)..(outerHalf + 6)) {
        val py = cy + dy
        if (py !in 0 until h) continue
        for (dx in -(outerHalf + 6)..(outerHalf + 6)) {
          val px = cx + dx
          if (px !in 0 until w) continue
          val ax = kotlin.math.abs(dx)
          val ay = kotlin.math.abs(dy)
          val v = when {
            ax <= innerHalf && ay <= innerHalf -> 22
            ax <= midHalf && ay <= midHalf -> 240
            ax <= outerHalf && ay <= outerHalf -> 22
            else -> 238
          }
          gray[py * w + px] = v
        }
      }
    }

    // 1) Dark desk + off-center + small (~52% frame) + tilted A4 quad
    val w1 = 420
    val h1 = 560
    val desk = IntArray(w1 * h1) { 52 } // dark wood desk
    // Paper sheet centered around (235, 310), size ~190 x 275, tilted ~10 degrees
    val tl1 = 155 to 165
    val tr1 = 335 to 190
    val bl1 = 120 to 425
    val br1 = 300 to 450
    // Fill approximate paper polygon interior white
    for (y in 145..470) {
      for (x in 105..355) {
        desk[y * w1 + x] = 236
      }
    }
    listOf(tl1, tr1, bl1, br1).forEach { (cx, cy) -> drawBullseye(desk, w1, h1, cx, cy, outerHalf = 8) }

    val det1 = com.example.util.OpticalOmrScannerEngine.detectFourFiducialsOnGray(
      gray = desk,
      w = w1,
      h = h1,
      expectedAspectRatio = com.example.util.OpticalSheetGeometry.FRAME_W / com.example.util.OpticalSheetGeometry.FRAME_H
    )
    assertNotNull("Tilted off-center A4 on dark desk must be detected", det1)
    assertTrue(kotlin.math.hypot(det1!!.topLeft.x - tl1.first, det1.topLeft.y - tl1.second) < 4f)
    assertTrue(kotlin.math.hypot(det1.bottomRight.x - br1.first, det1.bottomRight.y - br1.second) < 4f)

    // 2) Horizontal Mini A5 sheet inside a portrait camera frame with padded rowStride & 90° rotation
    // Upright frame is 360 x 640 -> raw sensor frame (rotated 90° CW to upright) is width=640, height=360
    val uprightW = 360
    val uprightH = 640
    val upright = IntArray(uprightW * uprightH) { 60 }
    // Mini A5 aspect ~1.436 -> width=260, height=181 (~28% of screen height — previously IMPOSSIBLE!)
    val aTl = 50 to 230
    val aTr = 310 to 232
    val aBl = 50 to 411
    val aBr = 310 to 413
    for (y in 210..432) {
      for (x in 30..330) {
        upright[y * uprightW + x] = 240
      }
    }
    listOf(aTl, aTr, aBl, aBr).forEach { (cx, cy) -> drawBullseye(upright, uprightW, uprightH, cx, cy, outerHalf = 7) }

    // Pack into raw 640x360 landscape Y-plane with padded rowStride = 704 (like Samsung devices!)
    val sensorW = uprightH // 640
    val sensorH = uprightW // 360
    val paddedStride = 704
    val luma = ByteArray(sensorH * paddedStride)
    for (uy in 0 until uprightH) {
      for (ux in 0 until uprightW) {
        val srcX = uy
        val srcY = sensorH - 1 - ux
        luma[srcY * paddedStride + srcX] = upright[uy * uprightW + ux].toByte()
      }
    }

    val detA5 = com.example.util.OpticalOmrScannerEngine.detectFourFiducialsFromLuma(
      luma = luma,
      width = sensorW,
      height = sensorH,
      rowStride = paddedStride,
      rotationDegrees = 90,
      expectedAspectRatio = com.example.util.OpticalSheetGeometry.HALF_FRAME_W / com.example.util.OpticalSheetGeometry.HALF_FRAME_H
    )
    assertNotNull("Mini A5 in portrait camera with padded rowStride & 90° rotation must be detected", detA5)
    assertEquals(uprightW, detA5!!.sourceWidth)
    assertEquals(uprightH, detA5.sourceHeight)
    assertTrue(kotlin.math.hypot(detA5.topLeft.x - aTl.first, detA5.topLeft.y - aTl.second) < 5f)
    assertTrue(kotlin.math.hypot(detA5.bottomRight.x - aBr.first, detA5.bottomRight.y - aBr.second) < 5f)

    // 3) Stability check
    val slightMove = detA5.copy(
      topLeft = com.example.util.OpticalOmrScannerEngine.Point2F(detA5.topLeft.x + 3f, detA5.topLeft.y - 2f)
    )
    val bigShake = detA5.copy(
      topLeft = com.example.util.OpticalOmrScannerEngine.Point2F(detA5.topLeft.x + 45f, detA5.topLeft.y)
    )
    assertTrue(com.example.util.OpticalOmrScannerEngine.areCornersStable(detA5, slightMove, uprightW, uprightH))
    assertFalse(com.example.util.OpticalOmrScannerEngine.areCornersStable(detA5, bigShake, uprightW, uprightH))
  }

  @Test
  fun testOpticalResultsMergeAndSmartStudentIdentity() {
    // 1. Local unsynced scan result must NEVER be wiped by an empty or stale remote Firestore list
    val localSaved = com.example.data.model.OpticalStudentScanResult(
      id = "exam1_st1",
      examId = "exam1",
      classId = "cls1",
      studentId = "st1",
      studentName = "Ali Yılmaz",
      studentNumber = "104",
      gradeSectionLabel = "4/A",
      booklet = "A",
      answersBySubject = mapOf("mat" to listOf("A", "B", "C")),
      scannedAt = 2000L
    )
    val remoteStale = localSaved.copy(
      answersBySubject = mapOf("mat" to listOf("A", "D", "C")),
      scannedAt = 1000L
    )
    val deletedGhost = localSaved.copy(id = "exam1_st_del", studentId = "st_del", scannedAt = 3000L)

    val mergedEmptyRemote = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalResults(
      local = listOf(localSaved),
      remote = emptyList(),
      deletedIds = emptySet()
    )
    assertEquals(1, mergedEmptyRemote.size)
    assertEquals("Ali Yılmaz", mergedEmptyRemote.first().studentName)

    val mergedWithTombstone = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalResults(
      local = listOf(localSaved, deletedGhost),
      remote = listOf(remoteStale, deletedGhost),
      deletedIds = setOf("exam1_st_del")
    )
    assertEquals(1, mergedWithTombstone.size)
    assertEquals(listOf("A", "B", "C"), mergedWithTombstone.first().answersBySubject["mat"])

    // 2. Smart Student Identity: Registered student matched fast by leading-zero School No
    val roster = listOf(
      com.example.data.model.Student(id = "st1", studentNumber = "104", fullName = "Ali Yılmaz", gender = "ERKEK"),
      com.example.data.model.Student(id = "st2", studentNumber = "205", fullName = "Ayşe Demir", gender = "KIZ")
    )
    val fastScan = com.example.util.OpticalOmrScannerEngine.ScanAnalysisResult(
      success = true,
      message = "OK",
      corners = null,
      decodedSchoolNumber = "0104"
    )
    val fastId = com.example.util.OpticalOmrScannerEngine.resolveStudentIdentityFromScan(fastScan, roster, "4/A")
    assertTrue(fastId.isClearlyIdentified)
    assertTrue(fastId.matchedByFastPath)
    assertEquals("st1", fastId.studentId)
    assertEquals("Ali Yılmaz", fastId.studentName)

    // 3. Unregistered / external student with decoded Name + School No + Grade + Section
    val guestScan = com.example.util.OpticalOmrScannerEngine.ScanAnalysisResult(
      success = true,
      message = "OK",
      corners = null,
      decodedSchoolNumber = "777",
      decodedStudentName = "MEHMET KAYA",
      decodedGrade = "4",
      decodedSection = "B"
    )
    val guestId = com.example.util.OpticalOmrScannerEngine.resolveStudentIdentityFromScan(guestScan, roster, "4/A")
    assertTrue(guestId.isClearlyIdentified)
    assertFalse(guestId.matchedByFastPath)
    assertEquals("", guestId.studentId)
    assertEquals("MEHMET KAYA", guestId.studentName)
    assertEquals("777", guestId.studentNumber)
    assertEquals("4/B", guestId.gradeSectionLabel)

    // 4. Unknown / anonymous sheet MUST NOT be marked clearly identified (never auto-saved!)
    val unknownScan = com.example.util.OpticalOmrScannerEngine.ScanAnalysisResult(
      success = true,
      message = "OK",
      corners = null,
      decodedSchoolNumber = "",
      decodedStudentName = ""
    )
    val unknownId = com.example.util.OpticalOmrScannerEngine.resolveStudentIdentityFromScan(unknownScan, roster, "4/A")
    assertFalse(unknownId.isClearlyIdentified)
  }

  @Test
  fun testOpticalAnswerEditRecalculationAndRosterAutoComplete() {
    val roster = listOf(
      com.example.data.model.Student(id = "st_104", studentNumber = "104", fullName = "Zeynep Aksoy", gender = "KIZ"),
      com.example.data.model.Student(id = "st_205", studentNumber = "0205", fullName = "Kerem Yıldız", gender = "ERKEK")
    )

    // 1. Registered student with only School Number (leading zeros, empty name/studentId) MUST auto-complete!
    val rawUnenriched = com.example.data.model.OpticalStudentScanResult(
      id = "exam_live_ext_104",
      examId = "exam_live",
      classId = "cls_4a",
      studentId = "",
      studentName = "Öğrenci #0104",
      studentNumber = "0104",
      gradeSectionLabel = "",
      booklet = "A",
      answersBySubject = mapOf("mat" to listOf("B", "A", "C", "D")),
      scannedAt = 1000L
    )
    val enriched = com.example.util.OpticalOmrScannerEngine.enrichResultWithRoster(rawUnenriched, roster, "4/A")
    assertEquals("exam_live_st_104", enriched.id)
    assertEquals("st_104", enriched.studentId)
    assertEquals("Zeynep Aksoy", enriched.studentName)
    assertEquals("104", enriched.studentNumber)
    assertEquals("4/A", enriched.gradeSectionLabel)

    // Unregistered student must remain untouched
    val guestResult = rawUnenriched.copy(
      id = "exam_live_ext_999",
      studentNumber = "999",
      studentName = "Dış Öğrenci",
      gradeSectionLabel = "4/B"
    )
    val untouched = com.example.util.OpticalOmrScannerEngine.enrichResultWithRoster(guestResult, roster, "4/A")
    assertEquals("", untouched.studentId)
    assertEquals("Dış Öğrenci", untouched.studentName)
    assertEquals("4/B", untouched.gradeSectionLabel)

    // 2. Editing an answer on a saved result MUST immediately update all class analytics
    val exam = com.example.data.model.OpticalExamDefinition(
      id = "exam_live",
      classId = "cls_4a",
      title = "Deneme",
      subjects = listOf(com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 4)),
      choiceCount = 4,
      bookletCount = 1,
      penaltyRule = com.example.data.model.OpticalPenaltyRule.NONE,
      answerKeysByBooklet = mapOf("A" to mapOf("mat" to listOf("A", "B", "C", "D")))
    )
    val beforeReport = com.example.data.model.OpticalExamAnalyticsEngine.evaluateClass(exam, listOf(enriched))
    assertEquals(2, beforeReport.evaluations.first().totalCorrect) // C, D correct
    assertEquals(2, beforeReport.evaluations.first().totalWrong)   // B, A wrong
    assertEquals(50.0, beforeReport.avgScore100, 0.01)

    // Teacher taps Q1 -> A and Q2 -> B
    val edited = enriched.copy(
      answersBySubject = mapOf("mat" to listOf("A", "B", "C", "D")),
      scannedAt = 1000L
    )
    val afterReport = com.example.data.model.OpticalExamAnalyticsEngine.evaluateClass(exam, listOf(edited))
    assertEquals(4, afterReport.evaluations.first().totalCorrect)
    assertEquals(0, afterReport.evaluations.first().totalWrong)
    assertEquals(100.0, afterReport.avgScore100, 0.01)
    assertEquals(100.0, afterReport.subjectSummaries.first().successPercent, 0.01)
    assertEquals(1, afterReport.itemAnalyses.first().correctCount)

    // 3. Equal-timestamp merge MUST preserve the local edited answers (never revert to remote scanned version!)
    val mergedTie = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalResults(
      local = listOf(edited),
      remote = listOf(enriched.copy(scannedAt = 1000L)),
      deletedIds = emptySet()
    )
    assertEquals(listOf("A", "B", "C", "D"), mergedTie.first().answersBySubject["mat"])
  }

  @Test
  fun testOpticalAutoSave95PercentConfidenceThresholdAndBlocking() {
    val engine = com.example.util.OpticalOmrScannerEngine
    assertEquals(95, engine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT)

    // IEEE-754 safe percentage rounding & threshold check
    assertEquals(95, engine.confidencePercent(0.95f))
    assertEquals(94, engine.confidencePercent(0.94f))
    assertEquals(94, engine.confidencePercent(0.944f))
    assertEquals(100, engine.confidencePercent(1.05f))
    assertEquals(0, engine.confidencePercent(-0.1f))

    assertTrue(engine.meetsAutoSaveConfidenceThreshold(0.95f))
    assertTrue(engine.meetsAutoSaveConfidenceThreshold(0.99f))
    assertFalse(engine.meetsAutoSaveConfidenceThreshold(0.94f))
    assertFalse(engine.meetsAutoSaveConfidenceThreshold(0.944f))

    // 1. Clearly identified student + express ON + >= 95% -> auto-save allowed
    val allowed = engine.evaluateExpressAutoSave(
      isAnswerKeyMode = false,
      expressAutoSaveEnabled = true,
      averageConfidence = 0.95f,
      isStudentClearlyIdentified = true
    )
    assertTrue(allowed.shouldAutoSave)
    assertEquals(95, allowed.confidencePercent)
    assertEquals(com.example.util.OpticalOmrScannerEngine.AutoSaveBlockReason.NONE, allowed.blockReason)

    // 2. Clearly identified student + express ON + < 95% -> auto-save BLOCKED with LOW_CONFIDENCE
    val blockedLow = engine.evaluateExpressAutoSave(
      isAnswerKeyMode = false,
      expressAutoSaveEnabled = true,
      averageConfidence = 0.944f,
      isStudentClearlyIdentified = true
    )
    assertFalse(blockedLow.shouldAutoSave)
    assertEquals(94, blockedLow.confidencePercent)
    assertEquals(com.example.util.OpticalOmrScannerEngine.AutoSaveBlockReason.LOW_CONFIDENCE, blockedLow.blockReason)

    val blocked88 = engine.evaluateExpressAutoSave(
      isAnswerKeyMode = false,
      expressAutoSaveEnabled = true,
      averageConfidence = 0.88f,
      isStudentClearlyIdentified = true
    )
    assertFalse(blocked88.shouldAutoSave)
    assertEquals(88, blocked88.confidencePercent)
    assertEquals(com.example.util.OpticalOmrScannerEngine.AutoSaveBlockReason.LOW_CONFIDENCE, blocked88.blockReason)

    // 3. Unidentified student + 99% -> blocked for UNIDENTIFIED_STUDENT
    val blockedIdentity = engine.evaluateExpressAutoSave(
      isAnswerKeyMode = false,
      expressAutoSaveEnabled = true,
      averageConfidence = 0.99f,
      isStudentClearlyIdentified = false
    )
    assertFalse(blockedIdentity.shouldAutoSave)
    assertEquals(com.example.util.OpticalOmrScannerEngine.AutoSaveBlockReason.UNIDENTIFIED_STUDENT, blockedIdentity.blockReason)

    // 4. Answer key mode or express OFF -> never auto-saves
    val answerKeyDecision = engine.evaluateExpressAutoSave(
      isAnswerKeyMode = true,
      expressAutoSaveEnabled = true,
      averageConfidence = 0.99f,
      isStudentClearlyIdentified = true
    )
    assertFalse(answerKeyDecision.shouldAutoSave)
    assertEquals(com.example.util.OpticalOmrScannerEngine.AutoSaveBlockReason.NONE, answerKeyDecision.blockReason)

    val expressOffDecision = engine.evaluateExpressAutoSave(
      isAnswerKeyMode = false,
      expressAutoSaveEnabled = false,
      averageConfidence = 0.99f,
      isStudentClearlyIdentified = true
    )
    assertFalse(expressOffDecision.shouldAutoSave)
    assertEquals(com.example.util.OpticalOmrScannerEngine.AutoSaveBlockReason.NONE, expressOffDecision.blockReason)
  }

  @Test
  fun testOpticalAnswerKeyMergePreservesLocalOnTie() {
    val emptyExam = com.example.data.model.OpticalExamDefinition(
      id = "exam_key_1",
      classId = "cls_4a",
      title = "1. Deneme",
      subjects = listOf(
        com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 3),
        com.example.data.model.OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 2)
      ),
      choiceCount = 4,
      bookletCount = 2,
      answerKeysByBooklet = emptyMap(),
      updatedAt = 2000L
    )
    assertEquals(0, emptyExam.answeredKeyCount("B"))
    assertFalse(emptyExam.hasCompleteAnswerKey("B"))

    val scannedKeyExam = emptyExam.copy(
      answerKeysByBooklet = mapOf(
        "B" to mapOf(
          "mat" to listOf("A", "C", "D"),
          "fen" to listOf("B", "A")
        )
      ),
      updatedAt = 2000L
    )
    assertEquals(5, scannedKeyExam.answeredKeyCount("B"))
    assertTrue(scannedKeyExam.hasCompleteAnswerKey("B"))

    // Equal-timestamp remote (pre-save cloud state) MUST NOT wipe locally saved answer key
    val mergedTie = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalExams(
      local = listOf(scannedKeyExam),
      remote = listOf(emptyExam.copy(updatedAt = 2000L)),
      deletedIds = emptySet()
    )
    assertEquals(1, mergedTie.size)
    assertEquals(5, mergedTie.first().answeredKeyCount("B"))
    assertEquals(listOf("A", "C", "D"), mergedTie.first().answerKeysByBooklet["B"]?.get("mat"))

    // Older remote MUST NOT overwrite locally saved answer key
    val mergedOlderRemote = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalExams(
      local = listOf(scannedKeyExam),
      remote = listOf(emptyExam.copy(updatedAt = 1500L)),
      deletedIds = emptySet()
    )
    assertEquals(5, mergedOlderRemote.first().answeredKeyCount("B"))

    // Strictly newer remote snapshot IS adopted unless tombstoned
    val newerRemote = scannedKeyExam.copy(
      answerKeysByBooklet = mapOf(
        "B" to mapOf(
          "mat" to listOf("D", "D", "D"),
          "fen" to listOf("C", "C")
        )
      ),
      updatedAt = 3000L
    )
    val mergedNewer = com.example.data.repository.OpticalExamPersistenceHelper.mergeRemoteAndLocalExams(
      local = listOf(scannedKeyExam),
      remote = listOf(newerRemote),
      deletedIds = emptySet()
    )
    assertEquals(listOf("D", "D", "D"), mergedNewer.first().answerKeysByBooklet["B"]?.get("mat"))
  }

  @Test
  fun testQuotaOpt_RosterSummaryV2PreservesFullNamesAndKeepsLegacyFlagFalse() {
    // Legacy parent APKs rely on initializedByTeacher == false to avoid masked "Öğrenci" names in Birthday screen
    assertFalse(com.example.data.repository.ClassRegistryRepository.ROSTER_SUMMARY_INITIALIZED_BY_TEACHER)

    val s1 = com.example.data.model.Student(
      id = "s1",
      studentNumber = "12",
      fullName = "Zeynep Yılmaz",
      gender = "Kız",
      parentInviteCode = "SECRET123",
      parentEmail = "zeynep@example.com",
      parentIsOnline = false
    )
    val s2 = com.example.data.model.Student(
      id = "s2",
      studentNumber = "5",
      fullName = "Kerem Arslan",
      gender = "Erkek",
      parentInviteCode = "SECRET456"
    )

    // Signature stays stable across parent presence changes, but changes when fullName is edited
    val sigOffline = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(listOf(s1, s2))
    val sigOnline = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(
      listOf(s2, s1.copy(parentIsOnline = true, parentLastActiveMillis = 999_999L))
    )
    assertEquals(sigOffline, sigOnline)

    val sigRenamed = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(
      listOf(s1.copy(fullName = "Zeynep Kaya"), s2)
    )
    assertNotEquals(sigOffline, sigRenamed)

    // V2 roster placeholders carry full classmate names without leaking parent invite codes or emails
    val v2RosterEntries = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "12", fullName = "Zeynep Yılmaz", gender = "Kız", parentInviteCode = ""),
      com.example.data.model.Student(id = "s2", studentNumber = "5", fullName = "Kerem Arslan", gender = "Erkek", parentInviteCode = "")
    )
    val merged = com.example.data.repository.ClassRegistryRepository.mergeParentStudentsWithRoster(
      linkedStudents = listOf(s1),
      rosterPlaceholders = v2RosterEntries
    )
    assertEquals(2, merged.size)
    // Sorted by studentNumber ascending (5 then 12)
    assertEquals("Kerem Arslan", merged[0].fullName)
    assertEquals("", merged[0].parentInviteCode)
    assertNull(merged[0].parentEmail)
    assertEquals("Zeynep Yılmaz", merged[1].fullName)
    assertEquals("zeynep@example.com", merged[1].parentEmail)
  }

  @Test
  fun testQuotaOpt_DailyQuizDeviceLockEnforcesSingleDeviceAndOneMinuteCooldown() {
    val now = 1_700_000_000_000L
    val devA = "dev_anne_001"
    val devB = "dev_baba_002"

    // 1. Fresh quiz -> Device A acquires active lock
    val first = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = null,
      requestingDeviceId = devA,
      nowMs = now
    )
    assertTrue(first is com.example.util.QuizDeviceLockResult.Acquired)
    val acquired = first as com.example.util.QuizDeviceLockResult.Acquired
    assertEquals(now + com.example.util.DailyQuizPersistenceHelper.QUIZ_LOCK_LEASE_MS, acquired.leaseExpiresAtMs)

    val activeSnap = com.example.util.QuizDeviceLockSnapshot(
      lockedByDeviceId = devA,
      lockedByParentName = "Anne",
      status = "ACTIVE",
      leaseExpiresAtMs = acquired.leaseExpiresAtMs,
      cooldownUntilMs = 0L,
      updatedAtMs = now
    )

    // 2. While Device A is solving -> Device B is blocked
    val blockedActive = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = activeSnap,
      requestingDeviceId = devB,
      nowMs = now + 30_000L
    )
    assertTrue(blockedActive is com.example.util.QuizDeviceLockResult.BlockedActiveOnOtherDevice)
    assertEquals("Anne", (blockedActive as com.example.util.QuizDeviceLockResult.BlockedActiveOnOtherDevice).holderName)

    // 3. Same Device A can seamlessly resume while active
    val sameResumes = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = activeSnap,
      requestingDeviceId = devA,
      nowMs = now + 30_000L
    )
    assertTrue(sameResumes is com.example.util.QuizDeviceLockResult.Acquired)

    // 4. After Device A closes early -> Device B blocked during 60s cooldown, Device A still allowed
    val releaseTime = now + 45_000L
    val releasedSnap = activeSnap.copy(
      status = "RELEASED",
      leaseExpiresAtMs = 0L,
      cooldownUntilMs = releaseTime + com.example.util.DailyQuizPersistenceHelper.QUIZ_LOCK_COOLDOWN_MS,
      updatedAtMs = releaseTime
    )
    val blockedReleaseCooldown = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = releasedSnap,
      requestingDeviceId = devB,
      nowMs = releaseTime + 20_000L
    )
    assertTrue(blockedReleaseCooldown is com.example.util.QuizDeviceLockResult.BlockedCooldown)
    val cd = blockedReleaseCooldown as com.example.util.QuizDeviceLockResult.BlockedCooldown
    assertFalse(cd.completedByOtherDevice)
    assertEquals(40, cd.remainingCooldownSeconds)

    val sameDeviceAfterRelease = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = releasedSnap,
      requestingDeviceId = devA,
      nowMs = releaseTime + 20_000L
    )
    assertTrue(sameDeviceAfterRelease is com.example.util.QuizDeviceLockResult.Acquired)

    // 5. After 60s cooldown expires -> Device B is allowed
    val allowedAfterCooldown = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = releasedSnap,
      requestingDeviceId = devB,
      nowMs = releaseTime + com.example.util.DailyQuizPersistenceHelper.QUIZ_LOCK_COOLDOWN_MS + 1_000L
    )
    assertTrue(allowedAfterCooldown is com.example.util.QuizDeviceLockResult.Acquired)

    // 6. After Device A completes quiz -> Device B sees completed cooldown
    val completedSnap = releasedSnap.copy(status = "COMPLETED")
    val blockedCompleted = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = completedSnap,
      requestingDeviceId = devB,
      nowMs = releaseTime + 10_000L
    )
    assertTrue(blockedCompleted is com.example.util.QuizDeviceLockResult.BlockedCooldown)
    assertTrue((blockedCompleted as com.example.util.QuizDeviceLockResult.BlockedCooldown).completedByOtherDevice)

    // 7. Expired 4-minute lease (crash / dead battery) automatically recovers for Device B
    val recoveredAfterCrash = com.example.util.DailyQuizPersistenceHelper.evaluateQuizDeviceLock(
      existing = activeSnap,
      requestingDeviceId = devB,
      nowMs = acquired.leaseExpiresAtMs + 1_000L
    )
    assertTrue(recoveredAfterCrash is com.example.util.QuizDeviceLockResult.Acquired)
  }

  @Test
  fun testQuotaOpt_ReadingRecordsDeltaWatermarkAndTightLimits() {
    val now = 1_700_000_000_000L
    val rec = com.example.data.model.ReadingRecord(
      id = "r1",
      bookId = "b1",
      bookName = "Küçük Prens",
      pageCount = 112,
      studentId = "s1",
      studentName = "Ali",
      startDate = now - 86_400_000L,
      endDate = now - 10_000L,
      earnedStars = 2
    )

    // Before initial full sync -> null (full sync required once)
    assertNull(
      com.example.util.LibraryPersistenceHelper.computeDeltaReadingSinceMs(
        cachedRecords = listOf(rec),
        lastFullSyncAtMs = 0L,
        savedWatermarkMs = 0L,
        nowMs = now
      )
    )

    // Within 7-day window -> returns incremental delta cursor (maxEndDate - 60s overlap)
    val deltaSince = com.example.util.LibraryPersistenceHelper.computeDeltaReadingSinceMs(
      cachedRecords = listOf(rec),
      lastFullSyncAtMs = now - 3_600_000L,
      savedWatermarkMs = 0L,
      nowMs = now
    )
    assertEquals(rec.endDate - com.example.util.LibraryPersistenceHelper.READING_DELTA_OVERLAP_MS, deltaSince)

    // Past 7-day reconcile interval -> null (triggers periodic full reconciliation)
    assertNull(
      com.example.util.LibraryPersistenceHelper.computeDeltaReadingSinceMs(
        cachedRecords = listOf(rec),
        lastFullSyncAtMs = now - com.example.util.LibraryPersistenceHelper.READING_FULL_RECONCILE_INTERVAL_MS - 1_000L,
        savedWatermarkMs = rec.endDate,
        nowMs = now
      )
    )

    // Tightened quota constants
    assertEquals(25L, com.example.util.LibraryRequestPersistenceHelper.FIRESTORE_REQUESTS_LIMIT)
    assertEquals(15L * 60_000L, com.example.util.DailyQuizPersistenceHelper.PARENT_DAILY_QUIZ_ENTRY_TTL_MS)
    assertEquals(30L * 60_000L, com.example.util.DailyQuizPersistenceHelper.PARENT_SUBMISSIONS_TTL_MS)
  }

  @Test
  fun testOpticalExamEditorUnsavedChangesDetection() {
    val subjects = listOf(
      com.example.data.model.OpticalSubjectConfig(id = "turkce", name = "TÜRKÇE", questionCount = 15),
      com.example.data.model.OpticalSubjectConfig(id = "mat", name = "MATEMATİK", questionCount = 15)
    )
    val base = com.example.ui.screens.OpticalExamEditorSnapshot(
      title = "1. Deneme",
      gradeBadge = "4. SINIF",
      examDateYmd = "2026-12-23",
      choiceCount = 4,
      bookletCount = 2,
      penaltyRule = com.example.data.model.OpticalPenaltyRule.NONE,
      layoutType = com.example.data.model.OpticalSheetLayoutType.FULL_A4,
      subjects = subjects
    )

    // Identical or only whitespace difference -> no unsaved changes
    assertFalse(com.example.ui.screens.hasOpticalExamEditorChanges(base, base.copy(title = "  1. Deneme  ")))

    // Date change (reported bug scenario) -> unsaved changes detected
    assertTrue(com.example.ui.screens.hasOpticalExamEditorChanges(base, base.copy(examDateYmd = "2026-12-25")))

    // Layout, choice, booklet, penalty, subject count/name edits -> all detected
    assertTrue(
      com.example.ui.screens.hasOpticalExamEditorChanges(
        base,
        base.copy(layoutType = com.example.data.model.OpticalSheetLayoutType.HALF_A5_TWO_UP)
      )
    )
    assertTrue(com.example.ui.screens.hasOpticalExamEditorChanges(base, base.copy(choiceCount = 5)))
    assertTrue(com.example.ui.screens.hasOpticalExamEditorChanges(base, base.copy(bookletCount = 4)))
    assertTrue(
      com.example.ui.screens.hasOpticalExamEditorChanges(
        base,
        base.copy(subjects = listOf(subjects[0].copy(questionCount = 20), subjects[1]))
      )
    )
    assertTrue(
      com.example.ui.screens.hasOpticalExamEditorChanges(
        base,
        base.copy(subjects = listOf(subjects[0]))
      )
    )
  }

  @Test
  fun testScheduleNowAndNextSnapshotPhases() {
    val config = com.example.data.model.ScheduleConfig(
      firstLessonStartTime = "08:30",
      dailyLessonCount = 6,
      lessonDurationMinutes = 40,
      recessDurations = listOf(10, 10, 10, 10, 10),
      isLunchBreakActive = false
    )
    val lessons = com.example.util.ScheduleHelper.generateDefaultWeeklySchedule()

    fun mondayAt(hour: Int, minute: Int): java.util.Calendar = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.YEAR, 2026)
      set(java.util.Calendar.MONTH, java.util.Calendar.DECEMBER)
      set(java.util.Calendar.DAY_OF_MONTH, 21) // Monday
      set(java.util.Calendar.HOUR_OF_DAY, hour)
      set(java.util.Calendar.MINUTE, minute)
      set(java.util.Calendar.SECOND, 0)
    }

    // 1. Before school (08:05) -> First & Second lesson preview
    val before = com.example.util.ScheduleHelper.calculateNowAndNextSnapshot(config, lessons, mondayAt(8, 5))
    assertEquals(com.example.util.ScheduleDayPhase.BEFORE_SCHOOL, before.phase)
    assertEquals("TÜRKÇE", before.currentSlot?.title)
    assertEquals("MATEMATİK", before.nextSlot?.title)

    // 2. During Lesson 1 (08:45) -> 25 min remaining, Next is Lesson 2 (MATEMATİK)
    val inLesson = com.example.util.ScheduleHelper.calculateNowAndNextSnapshot(config, lessons, mondayAt(8, 45))
    assertEquals(com.example.util.ScheduleDayPhase.IN_LESSON, inLesson.phase)
    assertEquals("TÜRKÇE", inLesson.currentSlot?.title)
    assertEquals(25, inLesson.currentSlot?.remainingMinutes)
    assertEquals("MATEMATİK", inLesson.nextSlot?.title)

    // 3. During Recess 1 (09:15) -> Teneffüs, Next is Lesson 2 (MATEMATİK)
    val inRecess = com.example.util.ScheduleHelper.calculateNowAndNextSnapshot(config, lessons, mondayAt(9, 15))
    assertEquals(com.example.util.ScheduleDayPhase.IN_RECESS, inRecess.phase)
    assertEquals("Teneffüs Arası", inRecess.currentSlot?.title)
    assertEquals(5, inRecess.currentSlot?.remainingMinutes)
    assertEquals("MATEMATİK", inRecess.nextSlot?.title)

    // 4. After school (16:00) -> Completed summary with next day's first lesson
    val after = com.example.util.ScheduleHelper.calculateNowAndNextSnapshot(config, lessons, mondayAt(16, 0))
    assertEquals(com.example.util.ScheduleDayPhase.AFTER_SCHOOL, after.phase)
    assertNull(after.currentSlot)
    assertTrue(after.summarySubtitle?.contains("Salı") == true)

    // 5. Weekend (Saturday Dec 26, 2026) -> Weekend summary with Monday first lesson
    val saturday = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.YEAR, 2026)
      set(java.util.Calendar.MONTH, java.util.Calendar.DECEMBER)
      set(java.util.Calendar.DAY_OF_MONTH, 26)
      set(java.util.Calendar.HOUR_OF_DAY, 10)
      set(java.util.Calendar.MINUTE, 0)
    }
    val weekend = com.example.util.ScheduleHelper.calculateNowAndNextSnapshot(config, lessons, saturday)
    assertEquals(com.example.util.ScheduleDayPhase.WEEKEND, weekend.phase)
    assertTrue(weekend.summarySubtitle?.contains("Pazartesi") == true)
  }

  @Test
  fun testTeacherHomeLayoutReorderHideAndNormalize() {
    val helper = com.example.util.TeacherHomeLayoutHelper
    val known = listOf("a", "b", "c", "d")

    // Normalize removes unknown IDs, appends missing known IDs, and prevents hiding all items
    val normalized = helper.normalizeConfig(
      rawOrder = listOf("c", "unknown", "a", "c"),
      rawHidden = setOf("a", "b", "c", "d"),
      compactColumns = 2,
      allKnownIds = known
    )
    assertEquals(listOf("c", "a", "b", "d"), normalized.orderedIds)
    assertEquals(2, normalized.compactColumns)
    assertTrue("At least one shortcut must remain visible", normalized.hiddenIds.size < known.size)
    assertFalse(normalized.hiddenIds.contains("c"))

    // Move & swap
    assertEquals(listOf("b", "c", "a", "d"), helper.moveItem(listOf("a", "b", "c", "d"), "a", "c"))
    assertEquals(listOf("d", "b", "c", "a"), helper.swapItems(listOf("a", "b", "c", "d"), "a", "d"))

    // Shift skips hidden items cleanly
    val withHidden = com.example.util.TeacherHomeLayoutConfig(
      orderedIds = listOf("a", "b", "c", "d"),
      hiddenIds = setOf("b"),
      compactColumns = 3
    )
    val shiftedRight = helper.shiftVisibleItem(withHidden, "a", +1)
    assertEquals(listOf("b", "c", "a", "d"), shiftedRight.orderedIds)

    // Cannot hide the last remaining visible tile
    val onlyOneVisible = com.example.util.TeacherHomeLayoutConfig(
      orderedIds = listOf("a", "b"),
      hiddenIds = setOf("b")
    )
    assertEquals(onlyOneVisible, helper.toggleHidden(onlyOneVisible, "a"))
  }

  @Test
  fun testCrossDeviceUpdateValidationAndRecoveryHelpers() {
    val manager = com.example.util.AppUpdateManager

    // 1. Archive version upgrade validation
    assertTrue(manager.isArchiveVersionUpgrade(archiveVersionCode = 1120L, installedVersionCode = 1110L, expectedMinVersionCode = 1120))
    assertFalse(manager.isArchiveVersionUpgrade(archiveVersionCode = 1110L, installedVersionCode = 1110L, expectedMinVersionCode = 1120))
    assertFalse(manager.isArchiveVersionUpgrade(archiveVersionCode = 1115L, installedVersionCode = 1110L, expectedMinVersionCode = 1120))

    // 2. Signing certificate SHA-256 comparison
    assertTrue(manager.hasMatchingSigningDigest(setOf("AA11"), setOf("AA11", "BB22")))
    assertFalse(manager.hasMatchingSigningDigest(setOf("AA11"), setOf("CC33")))
    assertTrue(manager.hasMatchingSigningDigest(emptySet(), setOf("CC33")))

    // 3. Delete rules on validation failure
    assertTrue(manager.shouldDeleteApkOnValidationFailure(com.example.util.ApkValidationStatus.CORRUPT_ARCHIVE))
    assertTrue(manager.shouldDeleteApkOnValidationFailure(com.example.util.ApkValidationStatus.PACKAGE_MISMATCH))
    assertTrue(manager.shouldDeleteApkOnValidationFailure(com.example.util.ApkValidationStatus.VERSION_NOT_NEWER))
    assertFalse(manager.shouldDeleteApkOnValidationFailure(com.example.util.ApkValidationStatus.SIGNATURE_MISMATCH))

    // 4. Zip APK archive structure check
    val tmpCorrupt = java.io.File.createTempFile("biriz_corrupt", ".apk")
    val tmpValidZip = java.io.File.createTempFile("biriz_valid", ".apk")
    try {
      tmpCorrupt.writeBytes(ByteArray(60_000) { 0x41 })
      assertFalse(manager.isApkArchiveStructureValid(tmpCorrupt))

      java.util.zip.ZipOutputStream(tmpValidZip.outputStream()).use { zos ->
        zos.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
        zos.putNextEntry(java.util.zip.ZipEntry("AndroidManifest.xml"))
        zos.write(ByteArray(512) { 1 })
        zos.closeEntry()
        zos.putNextEntry(java.util.zip.ZipEntry("classes.dex"))
        zos.write(ByteArray(60_000) { 2 })
        zos.closeEntry()
      }
      assertTrue(manager.isApkArchiveStructureValid(tmpValidZip))
    } finally {
      tmpCorrupt.delete()
      tmpValidZip.delete()
    }

    // 5. PackageInstaller failure status mapping
    val abortedMsg = manager.mapPackageInstallerFailureMessage(android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED, null)
    val conflictMsg = manager.mapPackageInstallerFailureMessage(android.content.pm.PackageInstaller.STATUS_FAILURE_CONFLICT, null)
    val storageMsg = manager.mapPackageInstallerFailureMessage(android.content.pm.PackageInstaller.STATUS_FAILURE_STORAGE, null)
    assertTrue(abortedMsg.contains("iptal", ignoreCase = true) || abortedMsg.contains("güvenlik", ignoreCase = true))
    assertTrue(conflictMsg.contains("imza", ignoreCase = true) || conflictMsg.contains("çakışma", ignoreCase = true))
    assertTrue(storageMsg.contains("depolama", ignoreCase = true))

    // 6. InstallAttention state preservation in controller
    val info = com.example.util.UpdateInfo(
      isUpdateAvailable = true,
      currentVersionName = "1.01.10",
      currentVersionCode = 1110,
      latestVersionName = "1.01.20",
      latestVersionCode = 1120,
      downloadUrl = "https://github.com/CHNZL/biriz/releases/download/v1.01.20/Biriz.apk",
      releaseNotes = "Güncelleme düzeltmesi"
    )
    val fakeApk = java.io.File("/tmp/Biriz_v1120.apk")
    com.example.util.AppUpdateDownloadController.markInstalling(info, fakeApk)
    com.example.util.AppUpdateDownloadController.markInstallAttention(
      apkPath = fakeApk.absolutePath,
      versionCode = 1120,
      reason = "MIUI Optimizasyonu kurulumu durdurdu"
    )
    val current = com.example.util.AppUpdateDownloadController.state.value
    assertTrue(current is com.example.util.BackgroundUpdateState.InstallAttention)
    assertEquals(fakeApk.absolutePath, com.example.util.AppUpdateDownloadController.getActiveKeepFilePath())
    com.example.util.AppUpdateDownloadController.markIdle()
  }

  @Test
  fun testQuotaOptimizationPulseQuizzesAndCompactStarSummaries() {
    val nowMs = 1_760_000_000_000L
    val cachedQuiz = com.example.data.model.DailyQuiz(
      id = "q_100",
      classId = "58_merkez_suleyman_sami_kepenek_ilkokulu_4d",
      title = "Matematik",
      publishDateKey = "2026-12-24",
      endDateKey = "2026-12-25",
      createdAt = nowMs - 60_000L,
      updatedAt = nowMs - 60_000L
    )

    // 1. Pulse confirms no teacher quiz change -> 0 quiz reads (SkipUnmodified)
    val unchangedPulse = com.example.util.ClassActivityPulse(
      initialized = true,
      updatedAt = nowMs - 120_000L,
      domainTimestamps = mapOf(
        com.example.util.ActivityPulseDomain.DAILY_QUIZZES to (nowMs - 120_000L)
      )
    )
    assertEquals(
      com.example.util.DailyQuizPersistenceHelper.QuizFetchStrategy.SkipUnmodified,
      com.example.util.DailyQuizPersistenceHelper.decideQuizFetchStrategy(
        cachedQuizzes = listOf(cachedQuiz),
        lastFullSyncAtMs = nowMs - 30_000L,
        lastSyncMs = nowMs - 30_000L,
        pulse = unchangedPulse,
        force = false,
        nowMs = nowMs
      )
    )

    // 2. Teacher published/edited a quiz after last sync -> DeltaUpdatedOnly (only new/edited doc instead of full 8-doc window)
    val changedPulse = com.example.util.ClassActivityPulse(
      initialized = true,
      updatedAt = nowMs - 5_000L,
      domainTimestamps = mapOf(
        com.example.util.ActivityPulseDomain.DAILY_QUIZZES to (nowMs - 5_000L)
      )
    )
    val changedStrategy = com.example.util.DailyQuizPersistenceHelper.decideQuizFetchStrategy(
      cachedQuizzes = listOf(cachedQuiz),
      lastFullSyncAtMs = nowMs - 120_000L,
      lastSyncMs = nowMs - 120_000L,
      pulse = changedPulse,
      force = false,
      nowMs = nowMs
    )
    assertTrue(changedStrategy is com.example.util.DailyQuizPersistenceHelper.QuizFetchStrategy.DeltaUpdatedOnly)

    // 3. Legacy teacher APK without dailyQuizzesAt stamp -> DeltaNewOnly within 6h
    val legacyPulse = com.example.util.ClassActivityPulse(
      initialized = true,
      updatedAt = nowMs - 10_000L,
      domainTimestamps = emptyMap()
    )
    val legacyStrategy = com.example.util.DailyQuizPersistenceHelper.decideQuizFetchStrategy(
      cachedQuizzes = listOf(cachedQuiz),
      lastFullSyncAtMs = nowMs - 60_000L,
      lastSyncMs = nowMs - 60_000L,
      pulse = legacyPulse,
      force = false,
      nowMs = nowMs
    )
    assertTrue(legacyStrategy is com.example.util.DailyQuizPersistenceHelper.QuizFetchStrategy.DeltaNewOnly)
    assertEquals(
      cachedQuiz.createdAt - com.example.util.DailyQuizPersistenceHelper.INCREMENTAL_WATERMARK_OVERLAP_MS,
      (legacyStrategy as com.example.util.DailyQuizPersistenceHelper.QuizFetchStrategy.DeltaNewOnly).createdAfterMs
    )

    // 4. Compact student_star_summaries omits redundant classId/studentName/studentNumber/isLuckyBonus=false
    // while keeping required fields for backward compatibility with older APKs
    val starHelper = com.example.data.repository.StarRewardPersistenceHelper
    val sampleRecord = com.example.data.model.StarRewardRecord(
      id = "star_1",
      classId = "58_merkez_suleyman_sami_kepenek_ilkokulu_4d",
      studentId = "stu_7",
      studentName = "Zeynep Yılmaz",
      studentNumber = "145",
      categoryId = "cat_hw",
      categoryName = "Ödev",
      starCount = 3,
      note = "",
      isLuckyBonus = false,
      timestamp = nowMs - 10_000L
    )
    val compactMap = starHelper.buildCompactStarRecordMapForSummary(sampleRecord)
    assertEquals("star_1", compactMap["id"])
    assertEquals("stu_7", compactMap["studentId"])
    assertEquals("cat_hw", compactMap["categoryId"])
    assertEquals(3, compactMap["starCount"])
    assertFalse(compactMap.containsKey("classId"))
    assertFalse(compactMap.containsKey("studentName"))
    assertFalse(compactMap.containsKey("studentNumber"))
    assertFalse(compactMap.containsKey("isLuckyBonus"))
    assertFalse(compactMap.containsKey("note"))

    // 5. Monday/1st-of-month weekKey/monthKey rollover with 0 stars does NOT trigger rewrite storm
    val summaryWeek1 = com.example.data.repository.StudentStarSummary(
      studentId = "stu_7",
      totalStars = 12,
      totalRecords = 4,
      categoryTotals = mapOf("Ödev" to 12),
      recentStars = listOf(sampleRecord),
      weekKey = "2026-W51",
      thisWeekStars = 0,
      monthKey = "2026-11",
      thisMonthStars = 0,
      initializedByTeacher = true
    )
    val summaryWeek2 = summaryWeek1.copy(weekKey = "2026-W52", monthKey = "2026-12")
    assertEquals(
      starHelper.computeStudentSummarySignature(summaryWeek1),
      starHelper.computeStudentSummarySignature(summaryWeek2)
    )
  }

  @Test
  fun testTeacherBadgeConfigThresholdsAndSpecialAwards() {
    val customAward = com.example.util.StudentMilestoneBadgesHelper.TeacherSpecialBadgeAward(
      id = "aw_1",
      emoji = "🎖️",
      title = "Örnek Davranış",
      note = "Sınıf dayanışması",
      accentHex = 0xFF7C3AED,
      awardedAt = 1_700_000_000_000L
    )
    val customConfig = com.example.util.StudentMilestoneBadgesHelper.ClassBadgeConfig(
      showInParentPortal = true,
      enableReadingBadges = true,
      readingThresholds = listOf(3, 6, 12, 20),
      enableStreakBadges = false,
      enableExcellenceBadges = true,
      perfectQuizThreshold = 2,
      starThresholds = listOf(25, 60),
      teacherAwardsByStudent = mapOf("stu_1" to listOf(customAward))
    )

    val summary = com.example.util.StudentMilestoneBadgesHelper.computeMilestonesFromMetrics(
      completedBooksCount = 4,
      totalStars = 30,
      quizStreakDays = 7,
      perfectQuizCount = 2,
      config = customConfig,
      teacherAwards = customConfig.awardsForStudent("stu_1")
    )

    // Teacher special award must appear first
    assertEquals("teacher_aw_1", summary.earnedBadges.first().id)
    assertEquals(com.example.util.StudentMilestoneBadgesHelper.BadgeDomain.TEACHER_AWARD, summary.earnedBadges.first().domain)
    assertEquals("Sınıf dayanışması", summary.earnedBadges.first().subtitle)

    // Custom reading threshold (3 books) unlocked; streak disabled so 0 streak badges
    assertTrue(summary.earnedBadges.any { it.id == "books_5" && it.subtitle == "3+ Kitap" })
    assertFalse(summary.earnedBadges.any { it.domain == com.example.util.StudentMilestoneBadgesHelper.BadgeDomain.QUIZ_STREAK })
    assertNull(summary.nextStreakGoal)

    // Custom star & perfect quiz thresholds unlocked
    assertTrue(summary.earnedBadges.any { it.id == "perfect_3" })
    assertTrue(summary.earnedBadges.any { it.id == "stars_50" && it.subtitle == "25+ Yıldız" })

    // Next reading goal reflects custom threshold 6
    assertEquals(6, summary.nextReadingGoal?.target)
    assertEquals(2, summary.nextReadingGoal?.remaining)
  }

  @Test
  fun testOpticalPublishedClassStatsAndSyntheticParentReport() {
    val engine = com.example.data.model.OpticalExamAnalyticsEngine
    val subjects = listOf(
      com.example.data.model.OpticalSubjectConfig("turkce", "TÜRKÇE", 4),
      com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 4)
    )
    val exam = com.example.data.model.OpticalExamDefinition(
      id = "exam_pub_1",
      classId = "cls_4a",
      title = "1. Genel Deneme Sınavı",
      subjects = subjects,
      choiceCount = 4,
      bookletCount = 1,
      penaltyRule = com.example.data.model.OpticalPenaltyRule.NONE,
      answerKeysByBooklet = mapOf(
        "A" to mapOf(
          "turkce" to listOf("A", "B", "C", "D"),
          "mat" to listOf("A", "A", "B", "B")
        )
      )
    )
    val r1 = com.example.data.model.OpticalStudentScanResult(
      id = "res_1",
      examId = exam.id,
      classId = exam.classId,
      studentId = "s1",
      studentName = "Ali Yılmaz",
      studentNumber = "101",
      gradeSectionLabel = "4-A",
      booklet = "A",
      answersBySubject = mapOf(
        "turkce" to listOf("A", "B", "C", "D"), // 4/4
        "mat" to listOf("A", "A", "B", "B")     // 4/4 -> 100.0
      )
    )
    val r2 = com.example.data.model.OpticalStudentScanResult(
      id = "res_2",
      examId = exam.id,
      classId = exam.classId,
      studentId = "s2",
      studentName = "Ayşe Kaya",
      studentNumber = "102",
      gradeSectionLabel = "4-A",
      booklet = "A",
      answersBySubject = mapOf(
        "turkce" to listOf("A", "B", "C", "A"), // 3/4
        "mat" to listOf("A", "A", "C", "")      // 2/4 -> 5/8 = 62.5
      )
    )
    val r3 = com.example.data.model.OpticalStudentScanResult(
      id = "res_3",
      examId = exam.id,
      classId = exam.classId,
      studentId = "s3",
      studentName = "Mehmet Demir",
      studentNumber = "103",
      gradeSectionLabel = "4-B",
      booklet = "A",
      answersBySubject = mapOf(
        "turkce" to listOf("A", "C", "D", "A"), // 1/4
        "mat" to listOf("A", "B", "C", "D")     // 1/4 -> 2/8 = 25.0
      )
    )

    val stats = engine.buildPublishedClassStats(exam, listOf(r1, r2, r3))
    assertEquals(3, stats.participantCount)
    assertEquals(62.5, stats.avgScore100, 0.01)
    assertEquals(62.5, stats.medianScore100, 0.01)
    assertEquals(100.0, stats.highestScore100, 0.01)
    assertEquals(25.0, stats.lowestScore100, 0.01)

    // Standing lookup by studentId & number without leaking other student names
    val s1Standing = stats.standingFor("s1", "101")
    val s2Standing = stats.standingFor("s2", "102")
    assertEquals(1, s1Standing?.rank)
    assertEquals(2, s2Standing?.rank)
    assertEquals("4-A", s2Standing?.sectionLabel)
    assertEquals(2, s2Standing?.sectionRank)
    assertEquals(2, s2Standing?.sectionParticipantCount)

    // Question 1 of turkce was answered correctly by all 3 students -> 100.0%
    assertEquals(100.0, stats.questionSuccessPercents["turkce"]?.get(0) ?: 0.0, 0.01)

    // Synthetic parent report for PDF contains ONLY the child's evaluation but full class averages
    val parentReport = engine.buildSyntheticReportForParent(exam, r2, stats)
    assertEquals(1, parentReport.evaluations.size)
    assertEquals("s2", parentReport.evaluations.first().result.studentId)
    assertEquals(2, parentReport.evaluations.first().classRank)
    assertEquals(3, parentReport.participantCount)
    assertEquals(62.5, parentReport.avgScore100, 0.01)
    assertEquals(62.5, parentReport.medianScore100, 0.01)
  }

  @Test
  fun testOpticalIndividualQuestionRowsCoachingAndParentKvkkSafety() {
    val engine = com.example.data.model.OpticalExamAnalyticsEngine
    val subjects = listOf(
      com.example.data.model.OpticalSubjectConfig("turkce", "TÜRKÇE", 4),
      com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 4)
    )
    val exam = com.example.data.model.OpticalExamDefinition(
      id = "exam_ind_1",
      classId = "cls_4a",
      title = "2. Deneme Sınavı",
      subjects = subjects,
      choiceCount = 4,
      bookletCount = 1,
      layoutType = com.example.data.model.OpticalSheetLayoutType.HALF_A5_TWO_UP,
      continuousNumbering = true,
      penaltyRule = com.example.data.model.OpticalPenaltyRule.NONE,
      answerKeysByBooklet = mapOf(
        "A" to mapOf(
          "turkce" to listOf("A", "B", "C", "D"),
          "mat" to listOf("A", "B", "C", "")
        )
      )
    )
    val r1 = com.example.data.model.OpticalStudentScanResult(
      id = "res_1", examId = exam.id, classId = exam.classId,
      studentId = "s1", studentName = "Ali Yılmaz", studentNumber = "101",
      gradeSectionLabel = "4-A", booklet = "A",
      answersBySubject = mapOf(
        "turkce" to listOf("A", "B", "C", "D"),
        "mat" to listOf("A", "B", "C", "")
      )
    )
    val r2 = com.example.data.model.OpticalStudentScanResult(
      id = "res_2", examId = exam.id, classId = exam.classId,
      studentId = "s2", studentName = "Ayşe Kaya", studentNumber = "102",
      gradeSectionLabel = "4-A", booklet = "A",
      answersBySubject = mapOf(
        "turkce" to listOf("A", "B", "A", "D"), // Q3 wrong (class 66.7%)
        "mat" to listOf("*", "", "C", "B")     // Q5 double, Q6 blank, Q7 correct, Q8 no key
      )
    )
    val r3 = com.example.data.model.OpticalStudentScanResult(
      id = "res_3", examId = exam.id, classId = exam.classId,
      studentId = "s3", studentName = "Mehmet Demir", studentNumber = "103",
      gradeSectionLabel = "4-A", booklet = "A",
      answersBySubject = mapOf(
        "turkce" to listOf("A", "B", "C", "A"),
        "mat" to listOf("B", "B", "D", "")
      )
    )

    val classReport = engine.evaluateClass(exam, listOf(r1, r2, r3))
    assertEquals(3, classReport.participantCount)
    assertEquals(50.0, classReport.medianScore100, 0.01)
    assertEquals(4.0, classReport.subjectSummaries.first { it.subjectId == "turkce" }.highestNet, 0.01)
    assertEquals(3.0, classReport.subjectSummaries.first { it.subjectId == "mat" }.highestNet, 0.01)

    val stats = engine.buildPublishedClassStats(exam, listOf(r1, r2, r3))
    val parentReport = engine.buildSyntheticReportForParent(exam, r2, stats)

    // KVKK check: parent report carries anonymous itemAnalyses (choiceDistribution empty) & only 1 student
    assertEquals(1, parentReport.evaluations.size)
    assertEquals(8, parentReport.itemAnalyses.size)
    assertTrue(parentReport.itemAnalyses.all { it.choiceDistribution.isEmpty() })

    val parentEval = parentReport.evaluations.first()
    val rows = engine.buildIndividualQuestionRows(exam, parentReport, parentEval)
    assertEquals(8, rows.size)
    // Continuous mini exam numbering 1..8
    assertEquals((1..8).toList(), rows.map { it.questionNumber })

    assertEquals(com.example.data.model.OpticalQuestionOutcome.CORRECT, rows[0].outcome)
    assertEquals(com.example.data.model.OpticalQuestionOutcome.WRONG, rows[2].outcome)
    assertEquals("A", rows[2].givenChoice)
    assertEquals("C", rows[2].expectedChoice)
    assertEquals(66.67, rows[2].classSuccessPercent ?: 0.0, 0.5)
    assertEquals(com.example.data.model.OpticalQuestionOutcome.DOUBLE_MARKED, rows[4].outcome)
    assertEquals(com.example.data.model.OpticalQuestionOutcome.BLANK, rows[5].outcome)
    assertEquals(com.example.data.model.OpticalQuestionOutcome.NO_KEY, rows[7].outcome)

    val insights = engine.buildIndividualCoachingInsights(parentEval, rows)
    assertEquals("Gelişmekte", insights.performanceLabel)
    assertEquals("turkce", insights.strongestSubject?.subjectId)
    assertEquals("mat", insights.focusSubject?.subjectId)
    // Quick-win missed questions have classSuccessPercent >= 50 (e.g. Q3 at 66.67% and Q6 at 66.67%)
    assertTrue(insights.quickWinMissedQuestions.any { it.questionNumber == 3 })
    assertTrue(insights.quickWinMissedQuestions.any { it.questionNumber == 6 })
    assertEquals(listOf("TÜRKÇE" to listOf(3), "MATEMATİK" to listOf(5, 6)), insights.missedQuestionsBySubject)
    assertTrue(insights.challengingTotalCount > 0)
  }

  @Test
  fun testOpticalAnswerKeyShareTextAndBookletResolution() {
    val exam = com.example.data.model.OpticalExamDefinition(
      id = "exam_share_1",
      classId = "cls_4a",
      title = "1. Deneme",
      gradeBadge = "4. SINIF",
      examDateYmd = "2026-12-25",
      subjects = listOf(
        com.example.data.model.OpticalSubjectConfig("turkce", "TÜRKÇE", 6),
        com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 3)
      ),
      choiceCount = 4,
      bookletCount = 2,
      answerKeysByBooklet = mapOf(
        "A" to mapOf(
          "turkce" to listOf("A", "B", "", "D", "C", "A"),
          "mat" to listOf("C", "D", "A")
        ),
        "B" to mapOf(
          "turkce" to listOf("D", "C", "B", "A", "B", "D")
        )
      )
    )

    val helper = com.example.data.model.OpticalAnswerKeyShareHelper
    assertEquals(listOf("A", "B"), helper.filledBooklets(exam))
    assertEquals(listOf("A", "B"), helper.resolveTargetBooklets(exam, activeBooklet = "B", includeAllFilled = true))
    assertEquals(listOf("B"), helper.resolveTargetBooklets(exam, activeBooklet = "B", includeAllFilled = false))
    assertEquals("📋 1. Deneme — Cevap Anahtarı", helper.buildAnnouncementTitle(exam))

    val whatsappText = helper.buildShareText(
      exam = exam,
      classRoomName = "4/A",
      booklets = listOf("A", "B"),
      whatsappMarkdown = true
    )
    assertTrue(whatsappText.contains("*1. Deneme — Cevap Anahtarı*"))
    assertTrue(whatsappText.contains("*A KİTAPÇIĞI*"))
    assertTrue(whatsappText.contains("*B KİTAPÇIĞI*"))
    assertTrue(whatsappText.contains("1-A   2-B   3--   4-D   5-C"))
    assertTrue(whatsappText.contains("6-A"))
    assertTrue(whatsappText.contains("1-C   2-D   3-A"))

    val announcementText = helper.buildShareText(
      exam = exam,
      classRoomName = "4/A",
      booklets = listOf("A"),
      whatsappMarkdown = false
    )
    assertFalse(announcementText.contains("*"))
    assertTrue(announcementText.contains("1. Deneme — Cevap Anahtarı"))
    assertTrue(announcementText.contains("A KİTAPÇIĞI"))
    assertFalse(announcementText.contains("B KİTAPÇIĞI"))
    assertTrue(announcementText.contains("TÜRKÇE (6 Soru):"))

    val sampleRoster = listOf(
      com.example.data.model.Student(id = "s1", studentNumber = "101", fullName = "Ali Yılmaz", gender = "ERKEK"),
      com.example.data.model.Student(id = "s2", studentNumber = "", fullName = "Ayşe Demir", gender = "KIZ"),
      com.example.data.model.Student(id = "s3", studentNumber = "103", fullName = "Mehmet Kaya", gender = "ERKEK")
    )
    val selectedDisplay = helper.buildTargetStudentDisplayNames(sampleRoster, setOf("s1", "s2"))
    assertEquals(listOf("101 Ali Yılmaz", "Ayşe Demir"), selectedDisplay)
    assertTrue(helper.buildTargetStudentDisplayNames(sampleRoster, emptySet()).isEmpty())
  }

  @Test
  fun testOpticalQuestionDifficultyClassificationAndPerSubjectHardestFirstSorting() {
    val engine = com.example.data.model.OpticalExamAnalyticsEngine
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.VERY_HARD,
      engine.classifyQuestionDifficulty(0.0)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.VERY_HARD,
      engine.classifyQuestionDifficulty(24.9)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.HARD,
      engine.classifyQuestionDifficulty(25.0)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.HARD,
      engine.classifyQuestionDifficulty(44.9)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.MEDIUM,
      engine.classifyQuestionDifficulty(45.0)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.MEDIUM,
      engine.classifyQuestionDifficulty(69.9)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.EASY,
      engine.classifyQuestionDifficulty(70.0)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.EASY,
      engine.classifyQuestionDifficulty(84.9)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.VERY_EASY,
      engine.classifyQuestionDifficulty(85.0)
    )
    assertEquals(
      com.example.data.model.OpticalQuestionDifficulty.VERY_EASY,
      engine.classifyQuestionDifficulty(100.0)
    )
    assertEquals("Çok Zor", com.example.data.model.OpticalQuestionDifficulty.VERY_HARD.label)
    assertEquals("Çok Kolay", com.example.data.model.OpticalQuestionDifficulty.VERY_EASY.label)

    val exam = com.example.data.model.OpticalExamDefinition(
      id = "exam_diff_1",
      classId = "cls_4a",
      title = "Zorluk Analizi Deneme",
      gradeBadge = "4. SINIF",
      examDateYmd = "2026-12-25",
      subjects = listOf(
        com.example.data.model.OpticalSubjectConfig("turkce", "TÜRKÇE", 4),
        com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 3)
      ),
      choiceCount = 4,
      bookletCount = 1,
      answerKeysByBooklet = mapOf(
        "A" to mapOf(
          "turkce" to listOf("A", "B", "C", "D"),
          "mat" to listOf("B", "C", "A")
        )
      )
    )

    // 4 students:
    // TÜRKÇE correct counts -> Q1: 4/4 (100% Çok Kolay), Q2: 1/4 (25% Zor), Q3: 0/4 (0% Çok Zor), Q4: 2/4 (50% Orta)
    // MATEMATİK correct counts -> Q1: 3/4 (75% Kolay), Q2: 1/4 (25% Zor), Q3: 4/4 (100% Çok Kolay)
    fun scan(id: String, name: String, num: String, tr: List<String>, mat: List<String>) =
      com.example.data.model.OpticalStudentScanResult(
        id = id,
        examId = exam.id,
        classId = exam.classId,
        studentId = id,
        studentName = name,
        studentNumber = num,
        gradeSectionLabel = "4/A",
        booklet = "A",
        answersBySubject = mapOf("turkce" to tr, "mat" to mat)
      )

    val results = listOf(
      scan("s1", "Ali", "101", listOf("A", "B", "A", "D"), listOf("B", "C", "A")),
      scan("s2", "Ayşe", "102", listOf("A", "C", "B", "D"), listOf("B", "A", "A")),
      scan("s3", "Mehmet", "103", listOf("A", "D", "D", "A"), listOf("B", "D", "A")),
      scan("s4", "Zeynep", "104", listOf("A", "A", "A", "B"), listOf("D", "B", "A"))
    )

    val report = engine.evaluateClass(exam, results)
    val grouped = engine.groupItemsBySubjectHardestFirst(exam, report.itemAnalyses)

    // Both subjects appear in exam order and include ALL 7 questions (never capped at 5)
    assertEquals(2, grouped.size)
    assertEquals("turkce", grouped[0].first.id)
    assertEquals("mat", grouped[1].first.id)
    assertEquals(7, grouped.sumOf { it.second.size })

    val trItems = grouped[0].second
    assertEquals(listOf(3, 2, 4, 1), trItems.map { it.questionNumber })
    assertEquals(listOf(0, 1, 2, 4), trItems.map { it.correctCount })
    assertEquals(
      listOf(
        com.example.data.model.OpticalQuestionDifficulty.VERY_HARD,
        com.example.data.model.OpticalQuestionDifficulty.HARD,
        com.example.data.model.OpticalQuestionDifficulty.MEDIUM,
        com.example.data.model.OpticalQuestionDifficulty.VERY_EASY
      ),
      trItems.map { it.difficulty }
    )

    val matItems = grouped[1].second
    assertEquals(listOf(2, 1, 3), matItems.map { it.questionNumber })
    assertEquals(listOf(1, 3, 4), matItems.map { it.correctCount })
    assertEquals(
      listOf(
        com.example.data.model.OpticalQuestionDifficulty.HARD,
        com.example.data.model.OpticalQuestionDifficulty.EASY,
        com.example.data.model.OpticalQuestionDifficulty.VERY_EASY
      ),
      matItems.map { it.difficulty }
    )
  }

  @Test
  fun testOpticalPerSubjectStudentRankingAndTieHandling() {
    val engine = com.example.data.model.OpticalExamAnalyticsEngine
    val exam = com.example.data.model.OpticalExamDefinition(
      id = "exam_subj_rank_1",
      classId = "cls_4a",
      title = "Ders Bazlı Sıralama Testi",
      gradeBadge = "4. SINIF",
      examDateYmd = "2026-12-25",
      subjects = listOf(
        com.example.data.model.OpticalSubjectConfig("turkce", "TÜRKÇE", 4),
        com.example.data.model.OpticalSubjectConfig("mat", "MATEMATİK", 4)
      ),
      choiceCount = 4,
      bookletCount = 1,
      answerKeysByBooklet = mapOf(
        "A" to mapOf(
          "turkce" to listOf("A", "B", "C", "D"),
          "mat" to listOf("D", "C", "B", "A")
        )
      )
    )

    fun scan(id: String, name: String, num: String, tr: List<String>, mat: List<String>) =
      com.example.data.model.OpticalStudentScanResult(
        id = id,
        examId = exam.id,
        classId = exam.classId,
        studentId = id,
        studentName = name,
        studentNumber = num,
        gradeSectionLabel = "4/A",
        booklet = "A",
        answersBySubject = mapOf("turkce" to tr, "mat" to mat)
      )

    // Ali: Türkçe 4/4 (100%), Mat 1/4 (25%)
    // Ayşe: Türkçe 2/4 (50%), Mat 4/4 (100%)
    // Mehmet: Türkçe 2/4 (50% - tied with Ayşe), Mat 2/4 (50%)
    // Zeynep: Türkçe 0/4 (0%), Mat 1/4 (25% - tied with Ali)
    val results = listOf(
      scan("s1", "Ali", "101", listOf("A", "B", "C", "D"), listOf("D", "A", "A", "D")),
      scan("s2", "Ayşe", "102", listOf("A", "B", "A", "A"), listOf("D", "C", "B", "A")),
      scan("s3", "Mehmet", "103", listOf("A", "B", "D", "B"), listOf("D", "C", "A", "D")),
      scan("s4", "Zeynep", "104", listOf("D", "A", "A", "A"), listOf("D", "A", "A", "D"))
    )

    val report = engine.evaluateClass(exam, results)
    val allSubjectRankings = engine.buildSubjectRankings(report)

    assertEquals(2, allSubjectRankings.size)
    assertEquals("turkce", allSubjectRankings[0].first.id)
    assertEquals("mat", allSubjectRankings[1].first.id)

    // Türkçe sıralaması: Ali (#1, 100%), Ayşe (#2, 50%), Mehmet (#2, 50%), Zeynep (#4, 0%)
    val trRankings = allSubjectRankings[0].second
    assertEquals(listOf("Ali", "Ayşe", "Mehmet", "Zeynep"), trRankings.map { it.evaluation.result.studentName })
    assertEquals(listOf(1, 2, 2, 4), trRankings.map { it.subjectRank })
    // Türkçe sınıf ortalaması = (4+2+2+0)/4 = 2.0 net = 50%
    assertEquals(50.0, trRankings[0].diffFromClassAvgPercent, 0.01)
    assertEquals(0.0, trRankings[1].diffFromClassAvgPercent, 0.01)
    assertEquals(-50.0, trRankings[3].diffFromClassAvgPercent, 0.01)

    // Matematik sıralaması: Ayşe (#1, 100%), Mehmet (#2, 50%), Ali (#3, 25%), Zeynep (#3, 25%)
    val matRankings = allSubjectRankings[1].second
    assertEquals(listOf("Ayşe", "Mehmet", "Ali", "Zeynep"), matRankings.map { it.evaluation.result.studentName })
    assertEquals(listOf(1, 2, 3, 3), matRankings.map { it.subjectRank })
    // Matematik sınıf ortalaması = (4+2+1+1)/4 = 2.0 net = 50%
    assertEquals(50.0, matRankings[0].diffFromClassAvgPercent, 0.01)
    assertEquals(0.0, matRankings[1].diffFromClassAvgPercent, 0.01)
    assertEquals(-25.0, matRankings[2].diffFromClassAvgPercent, 0.01)
  }

  @Test
  fun testOpticalExamTestPreviewStudentVisibilityAndIncrementalStatsUpdate() {
    val draft = com.example.data.model.OpticalExamDefinition(
      id = "exam_prev_1",
      classId = "cls1",
      title = "Deneme Sınavı 1",
      subjects = listOf(com.example.data.model.OpticalSubjectConfig("mat", "Matematik", 4)),
      choiceCount = 4,
      bookletCount = 1,
      answerKeysByBooklet = mapOf("A" to mapOf("mat" to listOf("A", "B", "C", "D"))),
      isPublishedToParents = false,
      previewStudentIds = emptyList()
    )

    // 1. Draft mode: hidden from everyone
    assertFalse(draft.isTestPreviewActive)
    assertFalse(draft.isVisibleToStudent("st_1"))
    assertFalse(draft.isVisibleToStudent("st_2"))
    assertFalse(draft.isVisibleToStudent(""))

    // 2. Test preview for selected student only: visible ONLY to st_1, hidden from others
    val testPreview = draft.copy(
      isPublishedToParents = false,
      previewStudentIds = listOf("st_1")
    )
    assertTrue(testPreview.isTestPreviewActive)
    assertTrue(testPreview.isVisibleToStudent("st_1"))
    assertFalse(testPreview.isVisibleToStudent("st_2"))

    // 3. Roster candidate matcher maps leading-zero school number to canonical student ID & flags missing papers
    val roster = listOf(
      com.example.data.model.Student(id = "st_1", studentNumber = "12", fullName = "Ali Yılmaz", gender = "ERKEK"),
      com.example.data.model.Student(id = "st_2", studentNumber = "15", fullName = "Ayşe Demir", gender = "KIZ")
    )
    val scan1 = com.example.data.model.OpticalStudentScanResult(
      id = "r1",
      examId = draft.id,
      classId = draft.classId,
      studentId = "",
      studentName = "Ali Yılmaz",
      studentNumber = "012",
      booklet = "A",
      answersBySubject = mapOf("mat" to listOf("A", "B", "C", "D"))
    )
    val candidates = com.example.ui.screens.buildPublishCandidates(draft, listOf(scan1), roster)
    assertEquals(2, candidates.size)
    val aliCandidate = candidates.first { it.canonicalStudentId == "st_1" }
    val ayseCandidate = candidates.first { it.canonicalStudentId == "st_2" }
    assertNotNull(aliCandidate.scanResult)
    assertEquals(100.0, aliCandidate.score100 ?: 0.0, 0.01)
    assertEquals(null, ayseCandidate.scanResult)

    // 4. Incremental class publish: initial 1 student -> later add missing 2nd student & recompute stats
    val firstStats = com.example.data.model.OpticalExamAnalyticsEngine.buildPublishedClassStats(draft, listOf(scan1))
    assertEquals(1, firstStats.participantCount)
    assertEquals(100.0, firstStats.avgScore100, 0.01)

    val scan2 = scan1.copy(
      id = "r2",
      studentId = "st_2",
      studentName = "Ayşe Demir",
      studentNumber = "15",
      answersBySubject = mapOf("mat" to listOf("A", "B", "A", "A"))
    )
    val updatedStats = com.example.data.model.OpticalExamAnalyticsEngine.buildPublishedClassStats(
      draft,
      listOf(scan1, scan2)
    )
    assertEquals(2, updatedStats.participantCount)
    assertEquals(75.0, updatedStats.avgScore100, 0.01)

    val fullPublished = testPreview.copy(
      isPublishedToParents = true,
      previewStudentIds = emptyList(),
      publishedClassStats = updatedStats
    )
    assertFalse(fullPublished.isTestPreviewActive)
    assertTrue(fullPublished.isVisibleToStudent("st_1"))
    assertTrue(fullPublished.isVisibleToStudent("st_2"))
  }

  @Test
  fun testMultiParentAnnouncementReadDeduplicationPreventsPrematureAllReadNotification() {
    val s1 = com.example.data.model.Student(
      id = "s1",
      studentNumber = "1",
      fullName = "Ali Yılmaz",
      gender = "Erkek",
      parentName = "Ayşe Yılmaz",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(email = "anne1@example.com", name = "Ayşe Yılmaz", linkedAt = "Bağlandı"),
        com.example.data.model.LinkedParentAccount(email = "baba1@example.com", name = "Mehmet Yılmaz", linkedAt = "Bağlandı")
      )
    )
    val s2 = com.example.data.model.Student(
      id = "s2",
      studentNumber = "2",
      fullName = "Beren Kaya",
      gender = "Kız",
      parentName = "Fatma Kaya"
    )
    val s3 = com.example.data.model.Student(
      id = "s3",
      studentNumber = "3",
      fullName = "Can Demir",
      gender = "Erkek",
      parentName = "Kemal Demir"
    )
    val roster = listOf(s1, s2, s3)
    val baseline = 1_765_000_000_000L
    val now = baseline + 10_000L

    // Ali Yılmaz'ın hem annesi hem babası + Beren Kaya'nın velisi okudu (toplam 3 receipt var ama Can Demir hâlâ okumadı!)
    val partialAnn = com.example.data.model.Announcement(
      id = "ann_multi_parent",
      classId = "c1",
      title = "Yılbaşı Duyurusu",
      content = "Detaylar",
      createdAt = now,
      updatedAt = now,
      deliveredToParentNames = com.example.util.AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
        com.example.data.model.AnnouncementTargetType.ALL_CLASS,
        emptyList(),
        roster
      ),
      readReceipts = mapOf(
        "1 Ali Yılmaz Velisi (Ayşe Yılmaz)" to (now + 100L),
        "1 Ali Yılmaz Velisi (Mehmet Yılmaz)" to (now + 200L),
        "2 Beren Kaya Velisi (Fatma Kaya)" to (now + 300L)
      ),
      poll = com.example.data.model.AnnouncementPoll(
        id = "poll_mp",
        question = "Katılacak mısınız?",
        options = listOf(
          com.example.data.model.PollOption(
            id = "o1",
            text = "Evet",
            voterParentNames = listOf(
              "1 Ali Yılmaz Velisi (Ayşe Yılmaz)",
              "1 Ali Yılmaz Velisi (Mehmet Yılmaz)",
              "2 Beren Kaya Velisi (Fatma Kaya)"
            )
          )
        )
      )
    )

    // Öğrenci listesi varken de yokken de 2/3 dönmeli, 3/3 dönmemeli!
    assertEquals(2 to 3, com.example.util.AnnouncementIdentityHelper.resolveAnnouncementReadSummary(partialAnn, roster))
    assertEquals(2 to 3, com.example.util.AnnouncementIdentityHelper.resolveAnnouncementReadSummary(partialAnn, emptyList()))
    assertEquals(2 to 3, com.example.util.AnnouncementIdentityHelper.resolvePollVoteSummary(partialAnn, partialAnn.poll!!, roster))
    assertEquals(2 to 3, com.example.util.AnnouncementIdentityHelper.resolvePollVoteSummary(partialAnn, partialAnn.poll!!, emptyList()))

    // "Duyuru Tüm Velilerce Okundu" ve "Anket Oylaması Tamamlandı" bildirimi ERKEN TETİKLENMEMELİ!
    val prematureWithRoster = com.example.util.ActivityNotificationHelper.evaluateTeacherOperationalNotifications(
      previousAnnouncements = listOf(partialAnn.copy(readReceipts = emptyMap(), poll = partialAnn.poll!!.copy(options = listOf(com.example.data.model.PollOption(id = "o1", text = "Evet"))))),
      currentAnnouncements = listOf(partialAnn),
      books = emptyList(),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now + 500L,
      students = roster
    )
    assertTrue(prematureWithRoster.newNotifications.isEmpty())

    val prematureWithoutRoster = com.example.util.ActivityNotificationHelper.evaluateTeacherOperationalNotifications(
      previousAnnouncements = null,
      currentAnnouncements = listOf(partialAnn),
      books = emptyList(),
      seenEventKeys = emptySet(),
      baselineTimestampMs = baseline,
      nowMs = now + 500L,
      students = emptyList()
    )
    assertTrue(prematureWithoutRoster.newNotifications.isEmpty())

    // 3. öğrencinin (Can Demir) velisi de okuyup oy kullandığında artık 3/3 olmalı ve bildirim tetiklenmeli!
    val completeAnn = partialAnn.copy(
      readReceipts = partialAnn.readReceipts + ("3 Can Demir Velisi (Kemal Demir)" to (now + 1_000L)),
      poll = partialAnn.poll!!.copy(
        options = listOf(
          partialAnn.poll!!.options.first().copy(
            voterParentNames = partialAnn.poll!!.options.first().voterParentNames + "3 Can Demir Velisi (Kemal Demir)"
          )
        )
      )
    )
    assertEquals(3 to 3, com.example.util.AnnouncementIdentityHelper.resolveAnnouncementReadSummary(completeAnn, roster))
    assertEquals(3 to 3, com.example.util.AnnouncementIdentityHelper.resolveAnnouncementReadSummary(completeAnn, emptyList()))

    val completeRes = com.example.util.ActivityNotificationHelper.evaluateTeacherOperationalNotifications(
      previousAnnouncements = listOf(partialAnn),
      currentAnnouncements = listOf(completeAnn),
      books = emptyList(),
      seenEventKeys = prematureWithRoster.updatedSeenKeys,
      baselineTimestampMs = baseline,
      nowMs = now + 1_500L,
      students = roster
    )
    assertTrue(completeRes.newNotifications.any { it.title.contains("Duyuru Tüm Velilerce Okundu") && it.message.contains("(3/3)") })
    assertTrue(completeRes.newNotifications.any { it.title.contains("Anket Oylaması Tamamlandı") && it.message.contains("(3/3)") })
  }

  @Test
  fun testDirectWhatsAppPhoneNormalizationAndFormatting() {
    val helper = com.example.util.DirectWhatsAppHelper
    assertEquals("905321234567", helper.normalizePhoneToWhatsAppDigits("0532 123 45 67"))
    assertEquals("905321234567", helper.normalizePhoneToWhatsAppDigits("5321234567"))
    assertEquals("905321234567", helper.normalizePhoneToWhatsAppDigits("+90 (532) 123-45-67"))
    assertEquals("905321234567", helper.normalizePhoneToWhatsAppDigits("0090 532 123 4567"))
    assertEquals("905321234567", helper.normalizePhoneToWhatsAppDigits("905321234567"))
    assertEquals("491701234567", helper.normalizePhoneToWhatsAppDigits("+49 170 123 4567"))
    assertEquals(null, helper.normalizePhoneToWhatsAppDigits("12345"))
    assertEquals(null, helper.normalizePhoneToWhatsAppDigits(""))
    assertEquals(null, helper.normalizePhoneToWhatsAppDigits("   "))

    assertEquals("0532 123 45 67", helper.formatPhoneForDisplay("905321234567"))
    assertEquals("0532 123 45 67", helper.formatPhoneForDisplay("5321234567"))
    assertEquals("+491701234567", helper.formatPhoneForDisplay("+49 170 123 4567"))
  }

  @Test
  fun testDirectWhatsAppContactPasteSanitizationAndLiveFormatting() {
    val helper = com.example.util.DirectWhatsAppHelper

    // Google Kişiler / Gmail görünmez yön ve boşluk karakterleri
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("\u202A+90\u00A0507\u00A0976\u00A069\u00A090\u202C"))
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("\uFEFF\u200E05079766990\u200F\u200B"))

    // Çok satırlı yapıştırmalar (gizli ikinci satır veya tekrarlanan numara)
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("05079766990\nKübra"))
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("Kübra\n0507 976 69 90"))
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("05079766990\n05079766990"))

    // Tam genişlikli (fullwidth) Unicode rakamlar
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("０５０７９７６６９９０"))
    assertEquals("0507 976 69 90", helper.formatPhoneForDisplay("０５０７９７６６９９０"))

    // Çift sıfırlı uluslararası ön ekler (+90 05XX..., 0090 05XX...)
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("+90 0507 976 69 90"))
    assertEquals("905079766990", helper.normalizePhoneToWhatsAppDigits("0090 0507 976 69 90"))

    // Anlık kutucuk biçimlendirme (0506 381 41 41)
    assertEquals("0507 976 69 90", helper.formatPhoneInputLive("05079766990"))
    assertEquals("0506 381 41 41", helper.formatPhoneInputLive("+90 (506) 381-41-41"))
    assertEquals("0506 381 41 41", helper.formatPhoneInputLive("5063814141"))
    assertEquals("0506 381 41 41", helper.formatPhoneInputLive("0090 506 381 41 41"))
    assertEquals("0506 381 41 41", helper.formatPhoneInputLive("905063814141"))
    assertEquals("0506 381 41 41", helper.formatPhoneInputLive("+90 0506 381 41 41"))
    assertEquals("0507 976 69 90", helper.formatPhoneInputLive("\u202A05079766990\u202C\nKübra"))
    assertEquals("+491701234567", helper.formatPhoneInputLive("+49 170 123 4567"))
    assertEquals("+994501234567", helper.formatPhoneInputLive("+994 50 123 45 67"))

    // İmleç ve boşluk sonrası Backspace davranışı
    assertEquals("0506 3" to 6, helper.formatPhoneInputWithCursor("0506", "05063", 5))
    assertEquals(
      "0506 381 41 41" to 14,
      helper.formatPhoneInputWithCursor("", "05063814141\n05063814141", 23)
    )
    // "0506 3" (index 4 boşluk) -> boşluğu silince önceki rakam ('6') da silinip "0503" olur
    assertEquals(
      "0503" to 3,
      helper.formatPhoneInputWithCursor("0506 3", "05063", 4)
    )
    // Ortada rakam silme imleci doğru rakamın ardından tutmalı
    assertEquals(
      "0503 814 14 1" to 3,
      helper.formatPhoneInputWithCursor("0506 381 41 41", "050 381 41 41", 3)
    )
  }

  @Test
  fun testDirectWhatsAppContactResolutionAndKvkkRosterPrivacy() {
    val helper = com.example.util.DirectWhatsAppHelper
    val multiParentStudent = com.example.data.model.Student(
      id = "s1",
      studentNumber = "1",
      fullName = "ALİ YILMAZ",
      gender = "Erkek",
      parentPhone = "0532 111 22 33",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(
          email = "anne@example.com",
          name = "Ayşe Yılmaz",
          phone = "+90 532 111 22 33",
          relationship = "Anne"
        ),
        com.example.data.model.LinkedParentAccount(
          email = "baba@example.com",
          name = "Mehmet Yılmaz",
          phone = "0533 444 55 66",
          relationship = "Baba"
        )
      )
    )
    // Aynı telefon numarası (parentPhone + anne) tekilleştirilmeli -> 2 benzersiz iletişim
    val contacts = helper.resolveParentContacts(multiParentStudent)
    assertEquals(2, contacts.size)
    assertEquals("905321112233", contacts[0].e164Digits)
    assertEquals("Ayşe Yılmaz (Anne)", contacts[0].label)
    assertEquals("905334445566", contacts[1].e164Digits)
    assertEquals("Mehmet Yılmaz (Baba)", contacts[1].label)

    // Henüz uygulaması bağlı olmayan öğrenci için öğretmen tarafından girilen parentPhone çalışmalı
    val unlinkedStudent = com.example.data.model.Student(
      id = "s2",
      studentNumber = "2",
      fullName = "ZEYNEP KAYA",
      gender = "Kız",
      parentPhone = "542 987 65 43"
    )
    val unlinkedContacts = helper.resolveParentContacts(unlinkedStudent)
    assertEquals(1, unlinkedContacts.size)
    assertEquals("905429876543", unlinkedContacts.first().e164Digits)
    assertEquals("0542 987 65 43", unlinkedContacts.first().displayPhone)

    // KVKK & Sıfır Kota Kontrolü: meta/students_roster imzası ASLA telefon numarası içermemeli veya telefon eklenince değişmemeli
    val withoutPhone = listOf(multiParentStudent.copy(parentPhone = null, linkedParents = emptyList()), unlinkedStudent.copy(parentPhone = null))
    val withPhone = listOf(multiParentStudent, unlinkedStudent)
    val sigWithout = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(withoutPhone)
    val sigWith = com.example.data.repository.ClassRegistryRepository.buildStudentRosterSummarySignature(withPhone)
    assertEquals(sigWithout, sigWith)
    assertFalse("Roster signature must never include parent phone numbers", sigWith.contains("532"))
    assertFalse("Roster signature must never include parent phone numbers", sigWith.contains("533"))
    assertFalse("Roster signature must never include parent phone numbers", sigWith.contains("542"))

    // Şablon yer tutucuları testi
    val classRoom = com.example.data.model.ClassRoom(
      id = "c1",
      cityName = "İstanbul",
      districtName = "Kadıköy",
      schoolName = "Atatürk İlkokulu",
      gradeLevel = 4,
      section = "A",
      teacherName = "Öğretmen"
    )
    val msg = helper.applyMessageTemplate(
      template = "Sayın {veli}, {ogrenci} ({sinif} - No {numara}) hakkında bilgi.",
      student = multiParentStudent,
      parentName = "Ayşe Yılmaz",
      classRoom = classRoom
    )
    assertEquals("Sayın Ayşe Yılmaz, ALİ YILMAZ (4/A - No 1) hakkında bilgi.", msg)
  }

  @Test
  fun testDirectGmailContactResolutionAndValidation() {
    val helper = com.example.util.DirectWhatsAppHelper
    assertTrue(helper.isValidEmail("veli@gmail.com"))
    assertTrue(helper.isValidEmail("ANNE.YILMAZ@gmail.com "))
    assertFalse(helper.isValidEmail("veli@biriz.app"))
    assertFalse(helper.isValidEmail("VELI@BIRIZ.APP"))
    assertFalse(helper.isValidEmail("not-an-email"))
    assertFalse(helper.isValidEmail("a@b"))
    assertFalse(helper.isValidEmail("veli @gmail.com"))

    val student = com.example.data.model.Student(
      id = "s10",
      studentNumber = "10",
      fullName = "DEFNE ARSLAN",
      gender = "Kız",
      parentEmail = "anne@gmail.com",
      linkedParents = listOf(
        com.example.data.model.LinkedParentAccount(
          email = "ANNE@gmail.com",
          name = "Selin Arslan",
          relationship = "Anne"
        ),
        com.example.data.model.LinkedParentAccount(
          email = "baba@gmail.com",
          name = "Murat Arslan",
          relationship = "Baba"
        ),
        com.example.data.model.LinkedParentAccount(
          email = "veli@biriz.app",
          name = "Placeholder",
          relationship = "Veli"
        )
      )
    )
    val emails = helper.resolveParentEmailContacts(student)
    assertEquals(2, emails.size)
    assertEquals("ANNE@gmail.com", emails[0].email)
    assertEquals("Selin Arslan (Anne)", emails[0].label)
    assertEquals("baba@gmail.com", emails[1].email)
    assertEquals("Murat Arslan (Baba)", emails[1].label)
  }

  @Test
  fun testSmartBoardPollVoteMergeAndResetSafety() {
    val existingVotes = mapOf("s1" to "optA", "s2" to "optB")

    // Aynı oylama ve aynı resetNonce: telefon faz/isim güncellemesi mevcut oyları silmemeli
    val preserved = com.example.util.SmartBoardHelper.mergePollVotesForSessionPatch(
      existingPollId = "poll_1",
      existingResetNonce = 0L,
      existingVotes = existingVotes,
      incomingPollId = "poll_1",
      incomingResetNonce = 0L,
      incomingVotes = emptyMap()
    )
    assertEquals(mapOf("s1" to "optA", "s2" to "optB"), preserved)

    // Aynı oylamada yeni gelen oy mevcut oylarla birleştirilmeli
    val merged = com.example.util.SmartBoardHelper.mergePollVotesForSessionPatch(
      existingPollId = "poll_1",
      existingResetNonce = 0L,
      existingVotes = existingVotes,
      incomingPollId = "poll_1",
      incomingResetNonce = 0L,
      incomingVotes = mapOf("s3" to "optA", "s2" to "optC", " " to "optA")
    )
    assertEquals(mapOf("s1" to "optA", "s2" to "optC", "s3" to "optA"), merged)

    // resetNonce arttığında (oylar sıfırlandığında) eski oylar temizlenmeli
    val reset = com.example.util.SmartBoardHelper.mergePollVotesForSessionPatch(
      existingPollId = "poll_1",
      existingResetNonce = 0L,
      existingVotes = existingVotes,
      incomingPollId = "poll_1",
      incomingResetNonce = 1L,
      incomingVotes = emptyMap()
    )
    assertTrue(reset.isEmpty())

    // Farklı pollId başladığında eski oylar taşınmamalı
    val newPoll = com.example.util.SmartBoardHelper.mergePollVotesForSessionPatch(
      existingPollId = "poll_1",
      existingResetNonce = 0L,
      existingVotes = existingVotes,
      incomingPollId = "poll_2",
      incomingResetNonce = 0L,
      incomingVotes = mapOf("s4" to "optB")
    )
    assertEquals(mapOf("s4" to "optB"), newPoll)
  }
}





