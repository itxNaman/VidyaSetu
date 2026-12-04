const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_001";
const OWNER_EMAIL = "itx.naman@gmail.com";
const TEACHER_UID = "teacher_uid_001";
const PARENT_A_UID = "parent_a_uid_001";
const PARENT_B_UID = "parent_b_uid_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256(input) {
  return crypto.createHash("sha256").update(input).digest("hex");
}

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("schools").doc("main_school").get());
  await assertFails(db.collection("branches").get());
  await assertFails(db.collection("academicClasses").get());
  await assertFails(db.collection("rolePermissions").get());
  await assertFails(db.collection("accountClaims").doc("PAR-2026-001").get());
  await assertFails(db.collection("users").doc(OWNER_UID).get());
  await assertFails(db.collection("students").get());
  await assertFails(db.collection("auditLogs").get());
});

test("Bootstrapped owner & spoofed unverified email check", async () => {
  const created = pastDate(5000);
  const spoofedDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofedDb.collection("users").doc(OWNER_UID).set({
      schoolUserId: "OWN-001",
      fullName: "Spoofed Owner",
      email: OWNER_EMAIL,
      role: "OWNER",
      branchIds: ["branch_main"],
      assignedWing: "ALL",
      linkedStudentIds: [],
      preferredLanguage: "en",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      schoolUserId: "OWN-001",
      fullName: "School Owner",
      email: OWNER_EMAIL,
      role: "OWNER",
      branchIds: ["branch_main"],
      assignedWing: "ALL",
      linkedStudentIds: [],
      preferredLanguage: "en",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ownerDb.collection("schools").doc("main_school").set({
      name: "VidyaSetu Public School",
      hindiName: "विद्यासेतु पब्लिक स्कूल",
      phone: "+919876543210",
      upiId: "school@upi",
      activeAcademicYear: "2026-27",
      ownerUid: OWNER_UID,
      latestApkVersionCode: 1,
      latestApkVersionName: "1.0.0",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Parent User ID + Password claim, privilege-escalation defense, and zero-trust child isolation", async () => {
  const created = pastDate(10000);
  const claimId = "PAR-2026-001";
  const secretHash = sha256(`${claimId}:Pass@1234`);
  const wrongHash = sha256(`${claimId}:WrongPass`);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("students").doc("stu_a1").set({
      admissionNo: "ADM-001",
      fullName: "Aarav Kumar",
      gender: "MALE",
      branchId: "branch_main",
      wing: "HOSTEL",
      board: "ICSE",
      classId: "cls_icse_5",
      className: "Class 5",
      section: "A",
      houseName: "Ashoka",
      hostelRoomTag: "Block A - 102",
      parentName: "Ramesh Kumar",
      parentPhone: "9876543210",
      emergencyContact: "9876543211",
      parentUids: [],
      linkedClaimIds: [claimId],
      status: "ACTIVE",
      deleted: false,
      createdByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    });

    await db.collection("students").doc("stu_b1").set({
      admissionNo: "ADM-002",
      fullName: "Ananya Verma",
      gender: "FEMALE",
      branchId: "branch_main",
      wing: "DAY_SCHOLAR",
      board: "CBSE",
      classId: "cls_cbse_4",
      className: "Class 4",
      section: "B",
      parentName: "Suresh Verma",
      parentPhone: "9123456789",
      emergencyContact: "9123456780",
      parentUids: [PARENT_B_UID],
      linkedClaimIds: ["PAR-2026-002"],
      status: "ACTIVE",
      deleted: false,
      createdByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    });

    await db.collection("students").doc("stu_a_deleted").set({
      admissionNo: "ADM-003",
      fullName: "Archived Child",
      gender: "MALE",
      branchId: "branch_main",
      wing: "DAY_SCHOLAR",
      board: "CBSE",
      classId: "cls_cbse_3",
      className: "Class 3",
      section: "A",
      parentName: "Ramesh Kumar",
      parentPhone: "9876543210",
      emergencyContact: "9876543211",
      parentUids: [PARENT_A_UID],
      linkedClaimIds: [claimId],
      status: "ARCHIVED",
      deleted: true,
      createdByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    });

    await db.collection("accountClaims").doc(claimId).set({
      schoolUserId: claimId,
      issuedPasswordHash: secretHash,
      role: "PARENT",
      fullName: "Ramesh Kumar",
      phone: "9876543210",
      branchIds: ["branch_main"],
      assignedWing: "ALL",
      linkedStudentIds: ["stu_a1"],
      claimedByUid: "",
      active: true,
      createdByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    });
  });

  const parentADb = testEnv.authenticatedContext(PARENT_A_UID).firestore();
  const parentBDb = testEnv.authenticatedContext(PARENT_B_UID).firestore();

  // 1. Cannot read unclaimed claim hash
  await assertFails(parentADb.collection("accountClaims").doc(claimId).get());

  // 2. Wrong password hash fails to claim
  await assertFails(
    parentADb.collection("accountClaims").doc(claimId).update({
      claimedByUid: PARENT_A_UID,
      passwordProof: wrongHash,
      updatedAt: pastDate(1000),
    })
  );

  // 3. Cannot self-assign OWNER role before claiming
  await assertFails(
    parentADb.collection("users").doc(PARENT_A_UID).set({
      schoolUserId: claimId,
      fullName: "Ramesh Kumar",
      role: "OWNER",
      branchIds: ["branch_main"],
      assignedWing: "ALL",
      linkedStudentIds: ["stu_a1"],
      preferredLanguage: "en",
      active: true,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // 4. Correct password hash claims account
  await assertSucceeds(
    parentADb.collection("accountClaims").doc(claimId).update({
      claimedByUid: PARENT_A_UID,
      passwordProof: secretHash,
      updatedAt: pastDate(1000),
    })
  );

  // 5. Claimant can read their own claim; Parent B still cannot
  await assertSucceeds(parentADb.collection("accountClaims").doc(claimId).get());
  await assertFails(parentBDb.collection("accountClaims").doc(claimId).get());

  // 6. Parent creates user profile matching claim (tampering linkedStudentIds fails)
  await assertFails(
    parentADb.collection("users").doc(PARENT_A_UID).set({
      schoolUserId: claimId,
      fullName: "Ramesh Kumar",
      role: "PARENT",
      branchIds: ["branch_main"],
      assignedWing: "ALL",
      linkedStudentIds: ["stu_a1", "stu_b1"],
      preferredLanguage: "en",
      active: true,
      createdAt: pastDate(900),
      updatedAt: pastDate(900),
    })
  );

  await assertSucceeds(
    parentADb.collection("users").doc(PARENT_A_UID).set({
      schoolUserId: claimId,
      fullName: "Ramesh Kumar",
      phone: "9876543210",
      role: "PARENT",
      branchIds: ["branch_main"],
      assignedWing: "ALL",
      linkedStudentIds: ["stu_a1"],
      preferredLanguage: "en",
      active: true,
      createdAt: pastDate(900),
      updatedAt: pastDate(900),
    })
  );

  // 7. Parent self-links uid onto pre-linked student stu_a1; rejected on stu_b1
  await assertSucceeds(
    parentADb.collection("students").doc("stu_a1").update({
      parentUids: [PARENT_A_UID],
      updatedAt: pastDate(800),
    })
  );
  await assertFails(
    parentADb.collection("students").doc("stu_b1").update({
      parentUids: [PARENT_B_UID, PARENT_A_UID],
      updatedAt: pastDate(800),
    })
  );

  // 8. Zero-Trust Isolation: Parent A filtered query succeeds (only stu_a1); unfiltered or stu_b1 or deleted fails
  const ownQuerySnap = await assertSucceeds(
    parentADb
      .collection("students")
      .where("parentUids", "array-contains", PARENT_A_UID)
      .where("deleted", "==", false)
      .get()
  );
  if (ownQuerySnap.size !== 1 || ownQuerySnap.docs[0].id !== "stu_a1") {
    throw new Error(`Expected 1 student (stu_a1), got ${ownQuerySnap.size}`);
  }

  await assertFails(parentADb.collection("students").get());
  await assertFails(parentADb.collection("students").doc("stu_b1").get());
  await assertFails(parentADb.collection("students").doc("stu_a_deleted").get());

  // 9. Parent cannot mutate student details, RBAC, or delete student
  await assertFails(
    parentADb.collection("students").doc("stu_a1").update({
      fullName: "Tampered",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(parentADb.collection("students").doc("stu_a1").delete());
});

test("Audit logs immutable & ghost field / future timestamp rejected", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    ownerDb.collection("auditLogs").doc("log_1").set({
      actorUid: OWNER_UID,
      actorName: "Owner",
      actorRole: "OWNER",
      action: "CREATE",
      targetCollection: "students",
      targetId: "stu_a1",
      summary: "Enrolled Aarav Kumar in ICSE Hostel Class 5",
      createdAt: pastDate(1000),
    })
  );

  await assertFails(
    ownerDb.collection("auditLogs").doc("log_1").update({
      summary: "Modified history",
    })
  );
  await assertFails(ownerDb.collection("auditLogs").doc("log_1").delete());

  // Reject future timestamp & @DocumentId 'id' field on student create
  await assertFails(
    ownerDb.collection("students").doc("stu_bad").set({
      id: "stu_bad",
      admissionNo: "ADM-999",
      fullName: "Bad Payload",
      gender: "MALE",
      branchId: "branch_main",
      wing: "DAY_SCHOLAR",
      board: "CBSE",
      classId: "cls_1",
      className: "Class 1",
      section: "A",
      parentName: "Parent",
      parentPhone: "9999999999",
      emergencyContact: "9999999999",
      parentUids: [],
      linkedClaimIds: [],
      status: "ACTIVE",
      deleted: false,
      createdByUid: OWNER_UID,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Inactive staff denied; active teacher can read/update students but cannot touch RBAC", async () => {
  const created = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TEACHER_UID).set({
      schoolUserId: "TCH-001",
      fullName: "Priya Sharma",
      role: "TEACHER",
      branchIds: ["branch_main"],
      assignedWing: "DAY_SCHOLAR",
      linkedStudentIds: [],
      preferredLanguage: "en",
      active: false,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("students").doc("stu_1").set({
      admissionNo: "ADM-010",
      fullName: "Rohan Das",
      gender: "MALE",
      branchId: "branch_main",
      wing: "DAY_SCHOLAR",
      board: "CBSE",
      classId: "cls_1",
      className: "Class 1",
      section: "A",
      parentName: "Mohan Das",
      parentPhone: "9876543210",
      emergencyContact: "9876543211",
      parentUids: [],
      linkedClaimIds: [],
      status: "ACTIVE",
      deleted: false,
      createdByUid: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    });
  });

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  // Inactive teacher denied
  await assertFails(teacherDb.collection("students").get());

  // Activate teacher
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(TEACHER_UID).update({ active: true });
  });

  await assertSucceeds(teacherDb.collection("students").get());
  await assertFails(
    teacherDb.collection("rolePermissions").doc("TEACHER").set({
      roleName: "TEACHER",
      labelEn: "Teacher",
      labelHi: "शिक्षक",
      allowedModules: ["RBAC_WRITE"],
      updatedByUid: TEACHER_UID,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});
