// Security-rules tests for AutoCare Hub, run against the LOCAL Firebase emulators
// (project id "demo-autocare" - no real Firebase project is involved).
// Run from the AutoCareHub folder:  cd firebase-tests && npm install && npm test
import { readFileSync } from "node:fs";
import { randomBytes } from "node:crypto";
import {
  initializeTestEnvironment, assertSucceeds, assertFails,
} from "@firebase/rules-unit-testing";
import {
  doc, getDoc, setDoc, updateDoc, deleteDoc, collection, query, where, getDocs,
  getCountFromServer, writeBatch, deleteField, serverTimestamp, Timestamp,
} from "firebase/firestore";
import { ref, uploadBytes, deleteObject, getBytes } from "firebase/storage";

const ROOT = process.argv[2];
const env = await initializeTestEnvironment({
  projectId: "demo-autocare",
  firestore: { rules: readFileSync(`${ROOT}/firestore.rules`, "utf8"), host: "127.0.0.1", port: 8080 },
  storage: { rules: readFileSync(`${ROOT}/storage.rules`, "utf8"), host: "127.0.0.1", port: 9199 },
});

let passed = 0, failed = 0;
async function check(name, fn) {
  try { await fn(); passed++; console.log("PASS", name); }
  catch (e) { failed++; console.log("FAIL", name, "-", e.message.split("\n")[0]); }
}

const now = Timestamp.now();
const vehicle = (userId, extra = {}) => ({
  vehicleId: "v1", userId, brand: "Toyota", model: "Corolla", registrationNumber: "ABC-123",
  year: 2020, vehicleType: "Car", fuelType: "Petrol", transmission: "Manual", mileage: 45000,
  status: "Active", imageUrl: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...extra,
});
const expense = (userId, extra = {}) => ({
  expenseId: "e1", userId, vehicleId: "v1", title: "Fuel", category: "Fuel", amount: 5000,
  expenseDate: now, description: null, receiptUrl: null, serviceRecordId: null, ...extra,
});
const record = (userId, extra = {}) => ({
  recordId: "r1", userId, vehicleId: "v1", serviceType: "Oil Change", serviceDate: now,
  mileage: 45000, cost: 6500, providerName: null, description: "Engine oil", notes: null, ...extra,
});
const reminder = (userId, extra = {}) => ({
  reminderId: "m1", userId, vehicleId: "v1", title: "Oil change", category: "Oil Change",
  dueDate: now, dueMileage: null, notes: null, status: "upcoming", ...extra,
});
const profile = (uid, role = "user") => ({
  uid, fullName: `${uid} Test`, email: `${uid}@example.com`, phone: "+923000000000", role,
  profileImageUrl: null, fcmToken: null, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
});

// Seed: admin profile, alice profile, one vehicle for alice (bypassing rules).
await env.withSecurityRulesDisabled(async (ctx) => {
  const db = ctx.firestore();
  await setDoc(doc(db, "users/admin1"), profile("admin1", "admin"));
  await setDoc(doc(db, "users/alice"), profile("alice"));
  await setDoc(doc(db, "vehicles/alice-car"), { ...vehicle("alice"), vehicleId: "alice-car" });
  await setDoc(doc(db, "serviceProviders/p1"), { name: "Demo - Workshop", address: "Islamabad", services: ["Oil Change"], isDemo: true, isActive: true });
});

const alice = env.authenticatedContext("alice").firestore();
const bob = env.authenticatedContext("bob").firestore();
const admin = env.authenticatedContext("admin1").firestore();
const anon = env.unauthenticatedContext().firestore();

// ---------- users ----------
await check("new user can create own profile as 'user'", () =>
  assertSucceeds(setDoc(doc(bob, "users/bob"), profile("bob"))));
await check("new user CANNOT create own profile as 'admin'", () =>
  assertFails(setDoc(doc(env.authenticatedContext("eve").firestore(), "users/eve"), profile("eve", "admin"))));
await check("user cannot create a profile for someone else", () =>
  assertFails(setDoc(doc(bob, "users/carol"), profile("carol"))));
await check("user can update own name/phone", () =>
  assertSucceeds(updateDoc(doc(alice, "users/alice"), { fullName: "Alice B", phone: "+923111111111", updatedAt: serverTimestamp() })));
await check("phone not in E.164 form is rejected", () =>
  assertFails(updateDoc(doc(alice, "users/alice"), { phone: "0311-1111111" })));
await check("one-letter name is rejected", () =>
  assertFails(updateDoc(doc(alice, "users/alice"), { fullName: "A" })));
await check("profile photo may be a compact inline JPEG (free-plan fallback)", () =>
  assertSucceeds(updateDoc(doc(alice, "users/alice"), { profileImageUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==" })));
await check("inline profile photo over the size cap is rejected", () =>
  assertFails(updateDoc(doc(alice, "users/alice"), { profileImageUrl: "data:image/jpeg;base64," + "A".repeat(70000) })));
await check("non-image data URI is rejected", () =>
  assertFails(updateDoc(doc(alice, "users/alice"), { profileImageUrl: "data:text/html;base64,PGgxPg==" })));
await check("registration with an invalid phone is rejected", () =>
  assertFails(setDoc(doc(env.authenticatedContext("dan").firestore(), "users/dan"), { ...profile("dan"), phone: "12345" })));
await check("user CANNOT promote self to admin", () =>
  assertFails(updateDoc(doc(alice, "users/alice"), { role: "admin" })));
await check("user cannot change own email field", () =>
  assertFails(updateDoc(doc(alice, "users/alice"), { email: "x@example.com" })));
await check("user can save and clear own FCM token", async () => {
  await assertSucceeds(updateDoc(doc(alice, "users/alice"), { fcmToken: "token-123" }));
  await assertSucceeds(updateDoc(doc(alice, "users/alice"), { fcmToken: deleteField() }));
});
await check("user cannot read another user's profile", () =>
  assertFails(getDoc(doc(bob, "users/alice"))));
await check("user cannot list all users", () =>
  assertFails(getDocs(collection(alice, "users"))));
await check("admin can list users and count them", async () => {
  await assertSucceeds(getDocs(collection(admin, "users")));
  await assertSucceeds(getCountFromServer(collection(admin, "users")));
});
await check("admin can change a user's role", () =>
  assertSucceeds(updateDoc(doc(admin, "users/bob"), { role: "admin", updatedAt: serverTimestamp() })));
await check("admin cannot set an invalid role", () =>
  assertFails(updateDoc(doc(admin, "users/bob"), { role: "superuser" })));
await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "users/bob"), { role: "user" }));
await check("unauthenticated access is denied", () =>
  assertFails(getDoc(doc(anon, "users/alice"))));

// ---------- vehicles ----------
await check("user can create own valid vehicle", () =>
  assertSucceeds(setDoc(doc(bob, "vehicles/bob-car"), { ...vehicle("bob"), vehicleId: "bob-car" })));
await check("user cannot create a vehicle owned by someone else", () =>
  assertFails(setDoc(doc(bob, "vehicles/fake"), vehicle("alice"))));
await check("invalid year is rejected", () =>
  assertFails(setDoc(doc(bob, "vehicles/old"), { ...vehicle("bob"), year: 1800 })));
await check("negative mileage is rejected", () =>
  assertFails(setDoc(doc(bob, "vehicles/neg"), { ...vehicle("bob"), mileage: -5 })));
await check("app query (userId == me) succeeds", () =>
  assertSucceeds(getDocs(query(collection(alice, "vehicles"), where("userId", "==", "alice")))));
await check("unfiltered vehicle list is denied for users", () =>
  assertFails(getDocs(collection(alice, "vehicles"))));
await check("query for another user's vehicles is denied", () =>
  assertFails(getDocs(query(collection(bob, "vehicles"), where("userId", "==", "alice")))));
await check("user cannot read another user's vehicle", () =>
  assertFails(getDoc(doc(bob, "vehicles/alice-car"))));
await check("user cannot edit another user's vehicle", () =>
  assertFails(updateDoc(doc(bob, "vehicles/alice-car"), { mileage: 1 })));
await check("owner cannot transfer vehicle to another user", () =>
  assertFails(updateDoc(doc(alice, "vehicles/alice-car"), { userId: "bob" })));
await check("owner can update mileage", () =>
  assertSucceeds(updateDoc(doc(alice, "vehicles/alice-car"), { mileage: 46000, updatedAt: serverTimestamp() })));
await check("reading a deleted/missing vehicle is allowed (shows 'not found')", () =>
  assertSucceeds(getDoc(doc(alice, "vehicles/does-not-exist"))));
await check("admin can list all vehicles", () =>
  assertSucceeds(getDocs(collection(admin, "vehicles"))));

// ---------- service records + linked expense (batch) ----------
await check("record + linked expense batch succeeds for owner", async () => {
  const b = writeBatch(alice);
  b.set(doc(alice, "serviceRecords/r1"), record("alice"));
  b.set(doc(alice, "expenses/e1"), expense("alice", { serviceRecordId: "r1", title: "Oil Change" }));
  await assertSucceeds(b.commit());
});
await check("child query (userId + vehicleId) succeeds", () =>
  assertSucceeds(getDocs(query(collection(alice, "serviceRecords"),
    where("userId", "==", "alice"), where("vehicleId", "==", "v1")))));
await check("expense with zero amount is rejected", () =>
  assertFails(setDoc(doc(alice, "expenses/e0"), expense("alice", { amount: 0 }))));
await check("other user cannot delete alice's expense", () =>
  assertFails(deleteDoc(doc(bob, "expenses/e1"))));

// ---------- inline photos (free-plan fallback) ----------
await check("vehicle photo stored inline is accepted", () =>
  assertSucceeds(setDoc(doc(alice, "vehicles/v-inline"), vehicle("alice", { vehicleId: "v-inline", imageUrl: "data:image/jpeg;base64," + "A".repeat(100000) }))));
await check("vehicle photo that is not a URL or JPEG data is rejected", () =>
  assertFails(setDoc(doc(alice, "vehicles/v-bad"), vehicle("alice", { vehicleId: "v-bad", imageUrl: "javascript:alert(1)" }))));
await check("editing a car to add a realistic ~157k-character inline photo is accepted", async () => {
  await assertSucceeds(setDoc(doc(alice, "vehicles/v-real"), vehicle("alice", { vehicleId: "v-real" })));
  const photo = "data:image/jpeg;base64," + randomBytes(118000).toString("base64");
  await assertSucceeds(setDoc(doc(alice, "vehicles/v-real"), vehicle("alice", { vehicleId: "v-real", imageUrl: photo })));
});
await check("receipt stored inline is accepted", () =>
  assertSucceeds(setDoc(doc(alice, "expenses/e-inline"), expense("alice", { expenseId: "e-inline", receiptUrl: "data:image/jpeg;base64," + "A".repeat(250000) }))));
await check("receipt over the inline cap is rejected", () =>
  assertFails(setDoc(doc(alice, "expenses/e-big"), expense("alice", { expenseId: "e-big", receiptUrl: "data:image/jpeg;base64," + "A".repeat(310000) }))));

// ---------- reminders ----------
await check("owner can create a reminder", () =>
  assertSucceeds(setDoc(doc(alice, "reminders/m1"), reminder("alice"))));
await check("reminder with unknown status is rejected", () =>
  assertFails(setDoc(doc(alice, "reminders/m2"), reminder("alice", { status: "later" }))));
await check("owner can mark reminder completed", () =>
  assertSucceeds(updateDoc(doc(alice, "reminders/m1"), { status: "completed", updatedAt: serverTimestamp() })));

// ---------- service providers ----------
await check("signed-in user can read providers", () =>
  assertSucceeds(getDocs(collection(alice, "serviceProviders"))));
await check("signed-out user cannot read providers", () =>
  assertFails(getDocs(collection(anon, "serviceProviders"))));
await check("normal user cannot add a provider", () =>
  assertFails(setDoc(doc(alice, "serviceProviders/p2"), { name: "X", address: "Y", services: ["A"] })));
await check("admin can add a provider", () =>
  assertSucceeds(setDoc(doc(admin, "serviceProviders/p2"), { name: "Demo - X", address: "Rawalpindi", phone: "+923000000009", services: ["Brakes"], rating: 4.2, isActive: true, isDemo: true })));
await check("provider rating above 5 is rejected", () =>
  assertFails(setDoc(doc(admin, "serviceProviders/p3"), { name: "Y", address: "Z", phone: "+923000000009", services: ["A"], rating: 7 })));
await check("provider with a local-format phone is rejected", () =>
  assertFails(setDoc(doc(admin, "serviceProviders/p4"), { name: "Demo - Z", address: "Islamabad", phone: "0300-1234567", services: ["A"] })));
await check("admin can delete user data documents", () =>
  assertSucceeds(deleteDoc(doc(admin, "expenses/e1"))));

// ---------- storage ----------
const jpeg = new Uint8Array([0xff, 0xd8, 0xff, 0xd9]);
const aliceSt = env.authenticatedContext("alice").storage();
const bobSt = env.authenticatedContext("bob").storage();
const adminSt = env.authenticatedContext("admin1").storage();
await check("owner can upload own vehicle photo", () =>
  assertSucceeds(uploadBytes(ref(aliceSt, "users/alice/vehicles/v1/photo.jpg"), jpeg, { contentType: "image/jpeg" })));
await check("owner can read own photo", () =>
  assertSucceeds(getBytes(ref(aliceSt, "users/alice/vehicles/v1/photo.jpg"))));
await check("other user cannot read alice's photo", () =>
  assertFails(getBytes(ref(bobSt, "users/alice/vehicles/v1/photo.jpg"))));
await check("other user cannot upload into alice's folder", () =>
  assertFails(uploadBytes(ref(bobSt, "users/alice/receipts/x.jpg"), jpeg, { contentType: "image/jpeg" })));
await check("non-image upload is rejected", () =>
  assertFails(uploadBytes(ref(aliceSt, "users/alice/receipts/x.pdf"), jpeg, { contentType: "application/pdf" })));
await check("file over 5 MB is rejected", () =>
  assertFails(uploadBytes(ref(aliceSt, "users/alice/profile/avatar.jpg"), new Uint8Array(5 * 1024 * 1024 + 1), { contentType: "image/jpeg" })));
await check("admin can delete a user's image", () =>
  assertSucceeds(deleteObject(ref(adminSt, "users/alice/vehicles/v1/photo.jpg"))));

await env.cleanup();
console.log(`\nRESULT: ${passed} passed, ${failed} failed`);
process.exit(failed ? 1 : 0);
