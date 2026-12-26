package com.example.finvault

import com.example.finvault.domain.model.SemCourseRow
import com.example.finvault.domain.model.VaultDocument
import com.example.finvault.domain.model.VaultDocumentFormatter
import com.example.finvault.domain.model.VaultDocumentType
import com.example.finvault.presentation.screens.EducationImageTooLargeException
import com.example.finvault.presentation.screens.MAX_EDUCATION_IMAGE_BYTES
import com.example.finvault.presentation.screens.readBoundedEducationImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class VaultDocumentTest {

    @Test
    fun aadhaarMasksFirstEightDigitsAndGroupsByFour() {
        assertEquals(
            "XXXX XXXX 9012",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.AADHAAR, "1234 5678 9012", revealed = false),
        )
        assertEquals(
            "1234 5678 9012",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.AADHAAR, "123456789012", revealed = true),
        )
    }

    @Test
    fun panMasksFirstFiveCharacters() {
        assertEquals(
            "XXXXX1234F",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.PAN, "abcde1234f", revealed = false),
        )
        assertEquals(
            "ABCDE1234F",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.PAN, "abcde1234f", revealed = true),
        )
    }

    @Test
    fun creditAndDebitCardsMaskAllExceptLastFourDigits() {
        assertEquals(
            "•••• •••• •••• 0366",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.CREDIT_CARD, "4532 0151 1283 0366", revealed = false),
        )
        assertEquals(
            "4532 0151 1283 0366",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.DEBIT_CARD, "4532015112830366", revealed = true),
        )
    }

    @Test
    fun vehicleRcStaysUppercasedAndReadable() {
        assertEquals(
            "TN 01 AB 1234",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.VEHICLE_RC, "tn 01 ab 1234", revealed = false),
        )
    }

    @Test
    fun sensitiveVehicleIdentifiersStayMaskedUntilRevealed() {
        assertEquals(
            "•••••••••••••7890",
            VaultDocumentFormatter.formatNumber(
                VaultDocumentType.OTHER,
                "MA1ABCD1234567890",
                revealed = false,
            ),
        )
        assertEquals(
            "MA1ABCD1234567890",
            VaultDocumentFormatter.formatNumber(
                VaultDocumentType.OTHER,
                "MA1ABCD1234567890",
                revealed = true,
            ),
        )
    }

    @Test
    fun drivingLicenceMasksPrefixKeepingLastFourChars() {
        assertEquals(
            "••-•• •••• 5678",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.DRIVING_LICENCE, "tn-01 2026 5678", revealed = false),
        )
        assertEquals(
            "TN-01 2026 5678",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.DRIVING_LICENCE, "tn-01 2026 5678", revealed = true),
        )
    }

    @Test
    fun bankAccountMasksAllExceptLastFourCharacters() {
        assertEquals(
            "••••••••••6789",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.BANK_ACCOUNT, "5010 0123 4567 89", revealed = false),
        )
        assertEquals(
            "50100123456789",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.BANK_ACCOUNT, "5010 0123 4567 89", revealed = true),
        )
        assertEquals(
            "1234",
            VaultDocumentFormatter.formatNumber(VaultDocumentType.BANK_ACCOUNT, "1234", revealed = false),
        )
    }

    @Test
    fun customerIdMasksPrefixKeepingLastThreeCharacters() {
        assertEquals(
            "•••••789",
            VaultDocumentFormatter.formatCustomerId("ab123789", revealed = false),
        )
        assertEquals(
            "AB123789",
            VaultDocumentFormatter.formatCustomerId("ab123789", revealed = true),
        )
        assertEquals(
            "",
            VaultDocumentFormatter.formatCustomerId("   ", revealed = false),
        )
    }

    @Test
    fun birthCertificateRegistrationNumberMasksPrefixKeepingLastFourChars() {
        assertEquals(
            "•-••••:••-•••••-••0001",
            VaultDocumentFormatter.formatNumber(
                VaultDocumentType.BIRTH_CERTIFICATE,
                "b-2026:00-00000-000001",
                revealed = false,
            ),
        )
        assertEquals(
            "B-2026:00-00000-000001",
            VaultDocumentFormatter.formatNumber(
                VaultDocumentType.BIRTH_CERTIFICATE,
                "b-2026:00-00000-000001",
                revealed = true,
            ),
        )
    }

    @Test
    fun birthCertificateParentUidMasksLikeAadhaar() {
        assertEquals(
            "XXXX XXXX 4321",
            VaultDocumentFormatter.formatNumber(
                VaultDocumentType.AADHAAR,
                "9876 5432 4321",
                revealed = false,
            ),
        )
        assertEquals(
            "9876 5432 4321",
            VaultDocumentFormatter.formatNumber(
                VaultDocumentType.AADHAAR,
                "987654324321",
                revealed = true,
            ),
        )
    }

    @Test
    fun educationDocumentNumbersStayMaskedUntilRevealed() {
        listOf(
            VaultDocumentType.SSLC_MARKSHEET,
            VaultDocumentType.HSC_MARKSHEET,
            VaultDocumentType.TRANSFER_CERTIFICATE,
            VaultDocumentType.SEMESTER_MARKSHEET,
            VaultDocumentType.CONSOLIDATED_MARKSHEET,
            VaultDocumentType.COURSE_COMPLETION_CERTIFICATE,
            VaultDocumentType.DEGREE_CERTIFICATE,
        ).forEach { type ->
            assertEquals(
                "•••••••4321",
                VaultDocumentFormatter.formatNumber(type, "REG20254321", revealed = false),
            )
            assertEquals(
                "REG20254321",
                VaultDocumentFormatter.formatNumber(type, "REG20254321", revealed = true),
            )
        }
    }

    @Test
    fun educationDocumentImageImportRejectsFilesOverFourMegabytes() {
        var rejected = false
        try {
            readBoundedEducationImage(
                ByteArrayInputStream(ByteArray(MAX_EDUCATION_IMAGE_BYTES + 1)),
            )
        } catch (_: EducationImageTooLargeException) {
            rejected = true
        }

        assertTrue(rejected)
    }

    @Test
    fun parseHscSubjectsSplitsPipeDelimitedRowsAndSkipsBlanks() {
        val rows = VaultDocumentFormatter.parseHscSubjects(
            """
            TAMIL | - | - | 150 | ONE FIVE ZERO | P

            PHYSICS | 090 | 045 | 135 | ONE THREE FIVE | P
            MATHEMATICS | 160
            """.trimIndent(),
        )
        assertEquals(3, rows.size)
        assertEquals("TAMIL", rows[0].subject)
        assertEquals("-", rows[0].theory)
        assertEquals("150", rows[0].total)
        assertEquals("ONE FIVE ZERO", rows[0].words)
        assertEquals("P", rows[0].result)
        assertEquals("PHYSICS", rows[1].subject)
        assertEquals("090", rows[1].theory)
        assertEquals("045", rows[1].practical)
        assertEquals("MATHEMATICS", rows[2].subject)
        assertEquals("160", rows[2].theory)
        assertEquals("", rows[2].total)
    }

    @Test
    fun parseHscSubjectsHandlesBilingualSslcRows() {
        val rows = VaultDocumentFormatter.parseHscSubjects(
            """
            தமிழ் / TAMIL | - | - | 080 | ZERO EIGHT ZERO | P
            * அறிவியல் / SCIENCE | 050 | 025 | 075 | ZERO SEVEN FIVE | P
            ** விருப்ப மொழி / OPTIONAL LANGUAGE | - | - | - | - | -
            """.trimIndent(),
        )
        assertEquals(3, rows.size)
        assertEquals("தமிழ் / TAMIL", rows[0].subject)
        assertEquals("080", rows[0].total)
        assertEquals("050", rows[1].theory)
        assertEquals("025", rows[1].practical)
        assertEquals("075", rows[1].total)
        assertEquals("** விருப்ப மொழி / OPTIONAL LANGUAGE", rows[2].subject)
    }

    @Test
    fun parseDlClassesSplitsPipeDelimitedRowsAndSkipsBlanks() {
        val rows = VaultDocumentFormatter.parseDlClasses(
            """
            MCWOG | XX01 | 01-01-2026 | NT

            LMV | XX01 | 01-01-2026 | NT | B123 | 02-01-2026 | RTO
            """.trimIndent(),
        )
        assertEquals(2, rows.size)
        assertEquals("MCWOG", rows[0].code)
        assertEquals("XX01", rows[0].issuedBy)
        assertEquals("NT", rows[0].category)
        assertEquals("", rows[0].badgeNumber)
        assertEquals("LMV", rows[1].code)
        assertEquals("B123", rows[1].badgeNumber)
        assertEquals("RTO", rows[1].badgeIssuedBy)
    }

    @Test
    fun transferCertificateRetainsOptionalStructuredFieldsAndMasksNumberByDefault() {
        val doc = VaultDocument(
            id = "tc-1",
            type = VaultDocumentType.TRANSFER_CERTIFICATE,
            title = "College Transfer Certificate",
            documentNumber = "TC-2022-7151",
            holderName = "Arun Kumar",
            secondaryLabel = "Sample College of Engineering",
            networkOrVariant = "MALE",
            fatherName = "Suresh Kumar",
            issueOrDob = "30.09.2000",
            birthDateWords = "THIRTIETH SEPTEMBER TWO THOUSAND",
            dateOfIssue = "25 NOV 2022",
            address = "123 College Road, City - 600001",
            tcAdmissionNo = "6361",
            tcInstitutionSubtitle = "Affiliated to Sample University",
            tcInstitutionPhone = "044-12345678",
            tcNationalityReligionCaste = "INDIAN",
            tcDateOfAdmission = "07.09.2018",
            tcDateOfLeaving = "19.11.2022",
            tcClassStudying = "B.E - FINAL YEAR",
            tcQualifiedForPromotion = "YES",
            tcFeesPaid = "YES",
            tcReasonForLeaving = "COMPLETED COURSE",
            tcConductAndCharacter = "GOOD",
            tcStation = "City",
            tcIssueDate = "27 NOV 2022",
        )
        assertEquals(true, doc.type.masksByDefault)
        assertEquals("6361", doc.tcAdmissionNo)
        assertEquals("GOOD", doc.tcConductAndCharacter)
        assertEquals("COMPLETED COURSE", doc.tcReasonForLeaving)
        assertEquals(
            "••-••••-7151",
            VaultDocumentFormatter.formatNumber(doc.type, doc.documentNumber, revealed = false),
        )
        assertEquals(
            "TC-2022-7151",
            VaultDocumentFormatter.formatNumber(doc.type, doc.documentNumber, revealed = true),
        )
    }

    @Test
    fun formatHscSubjectsRoundTripsStructuredRows() {
        val rows = listOf(
            com.example.finvault.domain.model.HscSubjectRow(
                subject = "Data Structures",
                theory = "CS301",
                practical = "4",
                total = "A+",
                words = "9",
                result = "P",
            ),
            com.example.finvault.domain.model.HscSubjectRow(
                subject = "Mathematics",
                theory = "MA301",
                total = "92",
            ),
        )
        val encoded = VaultDocumentFormatter.formatHscSubjects(rows)
        val decoded = VaultDocumentFormatter.parseHscSubjects(encoded)
        assertEquals(2, decoded.size)
        assertEquals("Data Structures", decoded[0].subject)
        assertEquals("CS301", decoded[0].theory)
        assertEquals("4", decoded[0].practical)
        assertEquals("A+", decoded[0].total)
        assertEquals("9", decoded[0].words)
        assertEquals("P", decoded[0].result)
        assertEquals("Mathematics", decoded[1].subject)
        assertEquals("MA301", decoded[1].theory)
        assertEquals("", decoded[1].practical)
        assertEquals("92", decoded[1].total)
    }

    @Test
    fun parseAndFormatSemCoursesSupportSevenColumnAndLegacySixColumnRows() {
        val rows = listOf(
            SemCourseRow(
                sem = "3",
                code = "20ZBS301",
                title = "Transforms and Partial Differential Equations",
                credits = "4",
                grade = "A",
                gradePoint = "8",
                result = "PASS",
            ),
        )
        val encoded = VaultDocumentFormatter.formatSemCourses(rows)
        val parsed = VaultDocumentFormatter.parseSemCourses(encoded)
        assertEquals(1, parsed.size)
        assertEquals("3", parsed[0].sem)
        assertEquals("20ZBS301", parsed[0].code)
        assertEquals("Transforms and Partial Differential Equations", parsed[0].title)
        assertEquals("4", parsed[0].credits)
        assertEquals("A", parsed[0].grade)
        assertEquals("8", parsed[0].gradePoint)
        assertEquals("PASS", parsed[0].result)

        val legacy = VaultDocumentFormatter.parseSemCourses("Fluid Mechanics | 20MPC305 | 3 | A | 8 | PASS")
        assertEquals(1, legacy.size)
        assertEquals("", legacy[0].sem)
        assertEquals("20MPC305", legacy[0].code)
        assertEquals("Fluid Mechanics", legacy[0].title)
        assertEquals("3", legacy[0].credits)
        assertEquals("A", legacy[0].grade)
        assertEquals("8", legacy[0].gradePoint)
        assertEquals("PASS", legacy[0].result)
    }

    @Test
    fun courseCompletionCertificateRetainsAuthorityFieldsAndMasksRegisterNo() {
        val doc = VaultDocument(
            id = "cc-1",
            type = VaultDocumentType.COURSE_COMPLETION_CERTIFICATE,
            title = "MBA Course Completion",
            documentNumber = "RA2052001010049",
            holderName = "Arun Kumar",
            secondaryLabel = "Sample Institute of Technology",
            semInstitutionSubtitle = "College of Management",
            hscMedium = "M.B.A. - Business Administration",
            issueOrDob = "2020 - 2022",
            semExamHeading = "May 2022",
            hscResult = "Results awaited",
            tcConductAndCharacter = "good",
            ccAuthorityName = "Dr. Sample Name",
            ccAuthorityTitle = "Dean",
            ccContactEmail = "info@example.edu",
        )
        assertEquals("Dean", doc.ccAuthorityTitle)
        assertEquals("Dr. Sample Name", doc.ccAuthorityName)
        assertEquals("info@example.edu", doc.ccContactEmail)
        assertEquals(
            "•••••••••••0049",
            VaultDocumentFormatter.formatNumber(doc.type, doc.documentNumber, revealed = false),
        )
        assertEquals(
            "RA2052001010049",
            VaultDocumentFormatter.formatNumber(doc.type, doc.documentNumber, revealed = true),
        )
    }

    @Test
    fun degreeCertificateRetainsCitationFieldsAndMasksRegisterNo() {
        val doc = VaultDocument(
            id = "deg-1",
            type = VaultDocumentType.DEGREE_CERTIFICATE,
            title = "B.E. Degree Certificate",
            documentNumber = "100105203032/RG",
            holderName = "Sample Graduate",
            secondaryLabel = "Sample University",
            tcClassStudying = "Bachelor of Engineering",
            hscMedium = "Computer Science and Engineering",
            semInstitutionSubtitle = "Faculty of Information and Communication Engineering",
            hscResult = "First Class",
            semExamHeading = "April 2014",
            tcStation = "Chennai 600 025, India",
            issueOrDob = "November 2014",
        )
        assertEquals("Bachelor of Engineering", doc.tcClassStudying)
        assertEquals("First Class", doc.hscResult)
        assertEquals("Chennai 600 025, India", doc.tcStation)
        assertEquals(
            "••••••••••32/RG",
            VaultDocumentFormatter.formatNumber(doc.type, doc.documentNumber, revealed = false),
        )
        assertEquals(
            "100105203032/RG",
            VaultDocumentFormatter.formatNumber(doc.type, doc.documentNumber, revealed = true),
        )
    }
}
