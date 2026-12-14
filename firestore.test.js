const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const PRIMARY_ADMIN_UID = "admin_kesra_uid";
const PRIMARY_ADMIN_EMAIL = "kesra.petamburan2026@gmail.com";

const CO_ADMIN_UID = "coadmin_lurah_uid";
const CO_ADMIN_EMAIL = "operator.petamburan@gmail.com";

const EMP_A_UID = "emp_ahmad_uid";
const EMP_A_EMAIL = "ahmad.ppsu@gmail.com";

const EMP_B_UID = "emp_siti_uid";
const EMP_B_EMAIL = "siti.ppsu@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function authedDb(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: emailVerified })
    .firestore();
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

async function seedTwoEmployeesAsAdmin() {
  const adminDb = authedDb(PRIMARY_ADMIN_UID, PRIMARY_ADMIN_EMAIL);
  const created = pastDate(5000);

  await assertSucceeds(
    adminDb.collection("personnel").doc("p_ahmad").set({
      createdByUid: PRIMARY_ADMIN_UID,
      employeeEmail: EMP_A_EMAIL,
      pjlpCode: "PJLP-2026-001",
      pin: "101",
      name: "Ahmad Fauzi",
      category: "PPSU",
      gender: "Laki-laki",
      role: "Petugas Kebersihan",
      zone: "RW 01",
      shift: "Pagi (07:00-16:00)",
      status: "Aktif",
      phone: "081234567890",
      nik: "3171071203900001",
      kkNumber: "3171070101100002",
      bpjsKesehatan: "0001234567890",
      bpjsKetenagakerjaan: "20012345678",
      address: "Jl. Petamburan II No. 12",
      contractStartDate: "2026-01-01",
      contractEndDate: "2026-12-31",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("personnel").doc("p_siti").set({
      createdByUid: PRIMARY_ADMIN_UID,
      employeeEmail: EMP_B_EMAIL,
      pjlpCode: "PJLP-2026-002",
      pin: "102",
      name: "Siti Aminah",
      category: "PPPK PW",
      gender: "Perempuan",
      role: "Taman & RTH",
      zone: "RW 02",
      shift: "Pagi (07:00-16:00)",
      status: "Aktif",
      phone: "081299998888",
      nik: "3171075504910003",
      createdAt: created,
      updatedAt: created,
    })
  );
  return { adminDb, created };
}

test("Unauthenticated users and unverified spoofed admin emails are completely blocked", async () => {
  await seedTwoEmployeesAsAdmin();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const spoofedAdminDb = authedDb("spoof_uid", PRIMARY_ADMIN_EMAIL, false);

  await assertFails(unauthDb.collection("personnel").get());
  await assertFails(unauthDb.collection("personnel").doc("p_ahmad").get());

  // Email spoofing test: matching admin email with email_verified = false MUST fail
  await assertFails(spoofedAdminDb.collection("personnel").get());
  await assertFails(spoofedAdminDb.collection("personnel").doc("p_ahmad").get());
  await assertFails(spoofedAdminDb.collection("zones").get());
});

test("Personnel RBAC: Admin sees all; Employee ONLY sees own record, cannot view other employees, and can only edit safe contact fields", async () => {
  const { adminDb } = await seedTwoEmployeesAsAdmin();
  const empADb = authedDb(EMP_A_UID, EMP_A_EMAIL);
  const empBDb = authedDb(EMP_B_UID, EMP_B_EMAIL);

  // Admin can list all personnel
  await assertSucceeds(adminDb.collection("personnel").get());

  // Employee A can query & get ONLY their own personnel record
  await assertSucceeds(empADb.collection("personnel").where("employeeEmail", "==", EMP_A_EMAIL).get());
  await assertSucceeds(empADb.collection("personnel").doc("p_ahmad").get());

  // Employee A CANNOT list all personnel (unfiltered query blocked)
  await assertFails(empADb.collection("personnel").get());

  // Employee A CANNOT query or read Employee B's PII
  await assertFails(empADb.collection("personnel").where("employeeEmail", "==", EMP_B_EMAIL).get());
  await assertFails(empADb.collection("personnel").doc("p_siti").get());

  // Employee B CANNOT read Employee A's PII
  await assertFails(empBDb.collection("personnel").doc("p_ahmad").get());

  // Employee A CAN update own safe self-service fields (phone, address, photoData)
  await assertSucceeds(
    empADb.collection("personnel").doc("p_ahmad").update({
      phone: "081200001111",
      address: "Jl. Petamburan IV No. 5",
      updatedAt: pastDate(),
    })
  );

  // Employee A CANNOT tamper with HR fields (zone, status, nik, employeeEmail, contract)
  await assertFails(
    empADb.collection("personnel").doc("p_ahmad").update({
      zone: "Posko",
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    empADb.collection("personnel").doc("p_ahmad").update({
      status: "Nonaktif",
      updatedAt: pastDate(),
    })
  );

  // Employee A CANNOT create new personnel or delete own record
  await assertFails(empADb.collection("personnel").doc("p_ahmad").delete());
  await assertFails(
    empADb.collection("personnel").doc("p_fake").set({
      createdByUid: EMP_A_UID,
      employeeEmail: EMP_A_EMAIL,
      pjlpCode: "PJLP-999",
      name: "Fake",
      category: "PPSU",
      gender: "Laki-laki",
      role: "Kebersihan",
      zone: "RW 01",
      shift: "Pagi",
      status: "Aktif",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Attendance RBAC: Employee records own GPS check-in/out integrated into Admin DB; cannot view or forge other employees", async () => {
  const { adminDb, created } = await seedTwoEmployeesAsAdmin();
  const empADb = authedDb(EMP_A_UID, EMP_A_EMAIL);
  const empBDb = authedDb(EMP_B_UID, EMP_B_EMAIL);

  // Employee A performs GPS Check-In
  await assertSucceeds(
    empADb.collection("attendance").doc("2026-12-14_p_ahmad").set({
      createdByUid: EMP_A_UID,
      employeeEmail: EMP_A_EMAIL,
      personnelId: "p_ahmad",
      personnelName: "Ahmad Fauzi",
      zone: "RW 01",
      date: "2026-12-14",
      monthKey: "2026-12",
      status: "HADIR",
      method: "GPS",
      checkInTime: "07:02",
      latitude: -6.1973,
      longitude: 106.8065,
      distanceMeters: 25.0,
      locationLabel: "Kelurahan Petamburan",
      notes: "Apel pagi",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Employee A performs GPS Check-Out (allowed fields only)
  await assertSucceeds(
    empADb.collection("attendance").doc("2026-12-14_p_ahmad").update({
      checkOutTime: "16:05",
      notes: "Selesai piket RW 01",
      updatedAt: pastDate(),
    })
  );

  // Employee A CANNOT alter status after check-in or fake OPERATOR method
  await assertFails(
    empADb.collection("attendance").doc("2026-12-14_p_ahmad").update({
      status: "IZIN",
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    empADb.collection("attendance").doc("2026-12-15_p_ahmad").set({
      createdByUid: EMP_A_UID,
      employeeEmail: EMP_A_EMAIL,
      personnelId: "p_ahmad",
      personnelName: "Ahmad Fauzi",
      zone: "RW 01",
      date: "2026-12-15",
      monthKey: "2026-12",
      status: "HADIR",
      method: "OPERATOR",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Employee A CANNOT forge attendance for Employee B's personnelId
  await assertFails(
    empADb.collection("attendance").doc("2026-12-14_p_siti").set({
      createdByUid: EMP_A_UID,
      employeeEmail: EMP_A_EMAIL,
      personnelId: "p_siti",
      personnelName: "Siti Aminah",
      zone: "RW 02",
      date: "2026-12-14",
      monthKey: "2026-12",
      status: "HADIR",
      method: "GPS",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin sees Ahmad's attendance in integrated DB
  await assertSucceeds(adminDb.collection("attendance").get());
  await assertSucceeds(adminDb.collection("attendance").doc("2026-12-14_p_ahmad").get());

  // Employee A reads own attendance list; Employee B CANNOT read Ahmad's attendance
  await assertSucceeds(empADb.collection("attendance").where("employeeEmail", "==", EMP_A_EMAIL).get());
  await assertFails(empADb.collection("attendance").get());
  await assertFails(empBDb.collection("attendance").doc("2026-12-14_p_ahmad").get());
  await assertFails(empBDb.collection("attendance").where("employeeEmail", "==", EMP_A_EMAIL).get());
});

test("Leave requests & Warning letters RBAC: Employee submits pending leave & reads own SP; only Admin approves leave or issues SP", async () => {
  const { adminDb, created } = await seedTwoEmployeesAsAdmin();
  const empADb = authedDb(EMP_A_UID, EMP_A_EMAIL);
  const empBDb = authedDb(EMP_B_UID, EMP_B_EMAIL);

  // Employee A submits leave request (MENUNGGU)
  await assertSucceeds(
    empADb.collection("leave_requests").doc("lv_ahmad_1").set({
      createdByUid: EMP_A_UID,
      employeeEmail: EMP_A_EMAIL,
      personnelId: "p_ahmad",
      personnelName: "Ahmad Fauzi",
      leaveType: "IZIN",
      startDate: "2026-12-18",
      endDate: "2026-12-18",
      reason: "Keperluan keluarga",
      status: "MENUNGGU",
      reviewerNote: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Employee A CANNOT self-approve on create or update
  await assertFails(
    empADb.collection("leave_requests").doc("lv_ahmad_cheat").set({
      createdByUid: EMP_A_UID,
      employeeEmail: EMP_A_EMAIL,
      personnelId: "p_ahmad",
      personnelName: "Ahmad Fauzi",
      leaveType: "CUTI",
      startDate: "2026-12-19",
      endDate: "2026-12-20",
      reason: "Liburan",
      status: "DISETUJUI",
      reviewerNote: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    empADb.collection("leave_requests").doc("lv_ahmad_1").update({
      status: "DISETUJUI",
      reviewerNote: "Self approved",
      updatedAt: pastDate(),
    })
  );

  // Admin approves Employee A's leave; terminal state locked afterwards
  await assertSucceeds(
    adminDb.collection("leave_requests").doc("lv_ahmad_1").update({
      status: "DISETUJUI",
      reviewerNote: "Disetujui Lurah",
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    adminDb.collection("leave_requests").doc("lv_ahmad_1").update({
      status: "DITOLAK",
      updatedAt: pastDate(),
    })
  );
  // Employee A cannot delete already-approved leave
  await assertFails(empADb.collection("leave_requests").doc("lv_ahmad_1").delete());
  // Employee B cannot view Ahmad's leave
  await assertFails(empBDb.collection("leave_requests").doc("lv_ahmad_1").get());

  // Admin issues SP1 for Ahmad; Ahmad can read it, cannot modify/delete it; Siti cannot read it
  await assertSucceeds(
    adminDb.collection("warning_letters").doc("sp_ahmad_1").set({
      createdByUid: PRIMARY_ADMIN_UID,
      employeeEmail: EMP_A_EMAIL,
      personnelId: "p_ahmad",
      personnelName: "Ahmad Fauzi",
      level: "SP1",
      violationCategory: "Keterlambatan Berulang",
      description: "Terlambat 3 hari berturut-turut",
      issuedDate: "2026-12-01",
      validUntilDate: "2027-03-01",
      status: "AKTIF",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(empADb.collection("warning_letters").where("employeeEmail", "==", EMP_A_EMAIL).get());
  await assertSucceeds(empADb.collection("warning_letters").doc("sp_ahmad_1").get());
  await assertFails(empADb.collection("warning_letters").doc("sp_ahmad_1").update({ status: "SELESAI", updatedAt: pastDate() }));
  await assertFails(empADb.collection("warning_letters").doc("sp_ahmad_1").delete());
  await assertFails(empBDb.collection("warning_letters").doc("sp_ahmad_1").get());
});

test("Co-Admin management & Zones RBAC: Primary admin can add co-admin who gains full Admin access; employees blocked from admin/zones", async () => {
  const { adminDb, created } = await seedTwoEmployeesAsAdmin();
  const coAdminDb = authedDb(CO_ADMIN_UID, CO_ADMIN_EMAIL);
  const empADb = authedDb(EMP_A_UID, EMP_A_EMAIL);

  // Before being added, Co-Admin cannot list personnel or zones, and cannot self-promote into /admins
  await assertFails(coAdminDb.collection("personnel").get());
  await assertFails(coAdminDb.collection("zones").get());
  await assertFails(
    coAdminDb.collection("admins").doc(CO_ADMIN_EMAIL).set({
      email: CO_ADMIN_EMAIL,
      name: "Self Promote",
      roleTitle: "Admin",
      addedByEmail: CO_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Primary Admin registers Co-Admin
  await assertSucceeds(
    adminDb.collection("admins").doc(CO_ADMIN_EMAIL).set({
      email: CO_ADMIN_EMAIL,
      name: "Operator Kelurahan",
      roleTitle: "Operator SDM",
      addedByEmail: PRIMARY_ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Now Co-Admin can verify own admin doc, list all personnel, and manage zones
  await assertSucceeds(coAdminDb.collection("admins").doc(CO_ADMIN_EMAIL).get());
  await assertSucceeds(coAdminDb.collection("personnel").get());
  await assertSucceeds(
    coAdminDb.collection("zones").doc("rw_01").set({
      createdByUid: CO_ADMIN_UID,
      code: "RW 01",
      name: "Zona RW 01 Petamburan",
      coordinatorName: "Hendra",
      targetHeadcount: 8,
      areaNotes: "Jalan Petamburan I - II",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Employee can check own admin doc (returns non-existent, no error) but CANNOT list admins or read zones
  await assertSucceeds(empADb.collection("admins").doc(EMP_A_EMAIL).get());
  await assertFails(empADb.collection("admins").doc(CO_ADMIN_EMAIL).get());
  await assertFails(empADb.collection("admins").get());
  await assertFails(empADb.collection("zones").get());

  // Primary admin email cannot be deleted
  await assertFails(coAdminDb.collection("admins").doc(PRIMARY_ADMIN_EMAIL).delete());
});

test("First-run atomic Admin bootstrap: first user can claim admin once via batch; subsequent employees permanently blocked", async () => {
  const firstOwnerDb = authedDb("first_owner_uid", "lurah.petamburan@gmail.com");
  const empADb = authedDb(EMP_A_UID, EMP_A_EMAIL);
  const ts = pastDate(2000);

  // Non-atomic self-promotion to /admins without /org_config/bootstrap MUST fail
  await assertFails(
    firstOwnerDb.collection("admins").doc("lurah.petamburan@gmail.com").set({
      email: "lurah.petamburan@gmail.com",
      name: "Lurah",
      roleTitle: "Admin Pengelola",
      addedByEmail: "lurah.petamburan@gmail.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Atomic batch creating /org_config/bootstrap + /admins/{email} succeeds ONCE
  const batch1 = firstOwnerDb.batch();
  batch1.set(firstOwnerDb.collection("org_config").doc("bootstrap"), {
    ownerEmail: "lurah.petamburan@gmail.com",
    ownerUid: "first_owner_uid",
    claimedAt: ts,
  });
  batch1.set(firstOwnerDb.collection("admins").doc("lurah.petamburan@gmail.com"), {
    email: "lurah.petamburan@gmail.com",
    name: "Lurah Petamburan",
    roleTitle: "Admin Pengelola",
    addedByEmail: "lurah.petamburan@gmail.com",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch1.commit());

  // Claimed admin can now access full organization personnel
  await assertSucceeds(firstOwnerDb.collection("personnel").get());

  // Subsequent employee CANNOT claim bootstrap again or overwrite it
  const batch2 = empADb.batch();
  batch2.set(empADb.collection("org_config").doc("bootstrap"), {
    ownerEmail: EMP_A_EMAIL,
    ownerUid: EMP_A_UID,
    claimedAt: pastDate(1000),
  });
  batch2.set(empADb.collection("admins").doc(EMP_A_EMAIL), {
    email: EMP_A_EMAIL,
    name: "Hijacker",
    roleTitle: "Admin",
    addedByEmail: EMP_A_EMAIL,
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertFails(batch2.commit());
  await assertFails(empADb.collection("org_config").doc("bootstrap").delete());
});

