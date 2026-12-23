/**
 * SwagTrack — Google Sheets Live Database & Google Drive Photo Backup Bridge
 *
 * SETUP (2 minutes, no Google Cloud Console required):
 * 1. Create a new blank Google Sheet at https://sheets.new (name it "SwagTrack Inventory").
 * 2. Click Extensions -> Apps Script.
 * 3. Delete any starter code, paste this entire file, and press Save (Ctrl+S).
 * 4. (Optional) Set SYNC_SECRET below to a personal passphrase and enter the same passphrase in the app.
 * 5. Click Deploy -> New deployment -> Select type: Web app
 *      - Execute as: Me
 *      - Who has access: Anyone
 *    Click Deploy, authorize Google Sheets & Drive access, and copy the Web App URL (ends in /exec).
 * 6. Paste that URL into SwagTrack -> Sync & Backup -> Connect Google Sheet!
 */

const SYNC_SECRET = ""; // Optional: set a passphrase here and match it in SwagTrack Settings
const PHOTO_FOLDER_NAME = "SwagTrack Photos";

const SHEETS = {
  INVENTORY: "Inventory",
  RESERVATIONS: "Reservations_IOUs",
  ACTIVITY: "Activity_Log",
  ORDERS: "Orders"
};

const HEADERS = {
  Inventory: [
    "ID", "Name", "SKU", "Category", "Color", "Size",
    "Garage_Available", "Garage_Reserved", "In_Car", "Incoming", "Total_Given_Out",
    "Garage_Bin", "Pack_Size", "Unit_Cost", "Notes", "Photo_URL", "Photo_Preview",
    "Updated_At", "Is_Deleted"
  ],
  Reservations_IOUs: [
    "ID", "Item_ID", "Item_Name", "SKU", "Quantity", "Recipient", "Store_Location",
    "Status", "Allocated_From_Stock", "Needed_Date", "Notes", "Created_At", "Updated_At"
  ],
  Activity_Log: [
    "ID", "Timestamp", "Action_Type", "Item_ID", "Item_Name", "SKU", "Quantity",
    "Recipient", "Store_Location", "Follow_Up_Required", "Follow_Up_Completed",
    "Follow_Up_Date", "Notes", "Updated_At"
  ],
  Orders: [
    "ID", "Order_Number", "Order_Date", "Ordered_By", "Shipping_Method",
    "Total_Cost", "Status", "Notes", "Created_At", "Received_At", "Updated_At"
  ]
};

/**
 * Automatically stamps Updated_At whenever you edit cells directly in Google Sheets,
 * so your manual Sheet edits always sync cleanly back to your Galaxy phone/tablet!
 */
function onEdit(e) {
  if (!e || !e.range) return;
  const sheet = e.range.getSheet();
  const name = sheet.getName();
  if (!HEADERS[name]) return;
  const row = e.range.getRow();
  if (row <= 1) return;

  const updatedCol = HEADERS[name].indexOf("Updated_At") + 1;
  if (updatedCol > 0 && e.range.getColumn() !== updatedCol) {
    sheet.getRange(row, updatedCol).setValue(Date.now());
  }
  // Generate an ID automatically if you manually add a brand-new row in Google Sheets
  const idCell = sheet.getRange(row, 1);
  if (!idCell.getValue()) {
    idCell.setValue(Utilities.getUuid());
  }
}

function doGet(e) {
  return jsonResponse({
    ok: true,
    service: "SwagTrack Sync Bridge",
    sheetName: SpreadsheetApp.getActiveSpreadsheet().getName(),
    sheetUrl: SpreadsheetApp.getActiveSpreadsheet().getUrl()
  });
}

function doPost(e) {
  try {
    const payload = JSON.parse(e.postData.contents || "{}");
    if (SYNC_SECRET && payload.secret !== SYNC_SECRET) {
      return jsonResponse({ ok: false, error: "Invalid sync secret token." });
    }

    const ss = SpreadsheetApp.getActiveSpreadsheet();
    ensureTabs(ss);

    const action = payload.action || "sync";
    if (action === "ping") {
      return jsonResponse({
        ok: true,
        sheetName: ss.getName(),
        sheetUrl: ss.getUrl(),
        message: "Connected to " + ss.getName()
      });
    }

    // 1. Upload any newly captured photos to Google Drive -> "SwagTrack Photos"
    const uploadedPhotos = {};
    if (payload.photoUploads && payload.photoUploads.length > 0) {
      const folder = getOrCreatePhotoFolder();
      payload.photoUploads.forEach(function (upload) {
        if (upload.itemId && upload.base64) {
          const url = savePhotoToDrive(folder, upload.fileName || (upload.itemId + ".jpg"), upload.base64);
          if (url) uploadedPhotos[upload.itemId] = url;
        }
      });
    }

    // Attach newly uploaded Drive URLs to incoming items
    const clientItems = (payload.items || []).map(function (it) {
      if (uploadedPhotos[it.id]) {
        it.drivePhotoUrl = uploadedPhotos[it.id];
      }
      return it;
    });

    const mode = action; // "sync" (2-way merge), "push" (app wins), "pull" (sheet wins)

    const mergedItems = syncTable(
      ss.getSheetByName(SHEETS.INVENTORY),
      HEADERS.Inventory,
      clientItems,
      mode,
      itemToRow,
      rowToItem
    );

    const mergedReservations = syncTable(
      ss.getSheetByName(SHEETS.RESERVATIONS),
      HEADERS.Reservations_IOUs,
      payload.reservations || [],
      mode,
      reservationToRow,
      rowToReservation
    );

    const mergedActivity = syncTable(
      ss.getSheetByName(SHEETS.ACTIVITY),
      HEADERS.Activity_Log,
      payload.activityLogs || [],
      mode,
      activityToRow,
      rowToActivity
    );

    const mergedOrders = syncTable(
      ss.getSheetByName(SHEETS.ORDERS),
      HEADERS.Orders,
      payload.orders || [],
      mode,
      orderToRow,
      rowToOrder
    );

    return jsonResponse({
      ok: true,
      sheetName: ss.getName(),
      sheetUrl: ss.getUrl(),
      syncedAt: Date.now(),
      uploadedPhotos: uploadedPhotos,
      items: mergedItems,
      reservations: mergedReservations,
      activityLogs: mergedActivity,
      orders: mergedOrders
    });
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  }
}

function ensureTabs(ss) {
  Object.keys(HEADERS).forEach(function (tabName) {
    let sheet = ss.getSheetByName(tabName);
    if (!sheet) {
      sheet = ss.insertSheet(tabName);
    }
    if (sheet.getLastRow() === 0) {
      const headers = HEADERS[tabName];
      sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
      sheet.setFrozenRows(1);
      sheet.getRange(1, 1, 1, headers.length)
        .setBackground("#1428A0")
        .setFontColor("#FFFFFF")
        .setFontWeight("bold");
      sheet.autoResizeColumns(1, headers.length);
    }
  });
}

function syncTable(sheet, headers, clientRows, mode, toRowFn, fromRowFn) {
  const existingMap = {};
  const lastRow = sheet.getLastRow();
  if (lastRow > 1) {
    const values = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
    values.forEach(function (row) {
      if (!row[0] && !row[1]) return;
      const obj = fromRowFn(row);
      if (!obj.id) obj.id = Utilities.getUuid();
      existingMap[obj.id] = obj;
    });
  }

  const mergedMap = {};
  if (mode === "push") {
    clientRows.forEach(function (c) { mergedMap[c.id] = c; });
  } else if (mode === "pull") {
    Object.keys(existingMap).forEach(function (id) { mergedMap[id] = existingMap[id]; });
  } else {
    // 2-way merge: newest Updated_At wins per record
    Object.keys(existingMap).forEach(function (id) { mergedMap[id] = existingMap[id]; });
    clientRows.forEach(function (c) {
      const s = existingMap[c.id];
      if (!s) {
        mergedMap[c.id] = c;
      } else {
        const clientTs = Number(c.updatedAt || 0);
        const sheetTs = Number(s.updatedAt || 0);
        if (clientTs >= sheetTs) {
          // Preserve Drive photo URL from Sheet if phone didn't have it yet
          if (!c.drivePhotoUrl && s.drivePhotoUrl) c.drivePhotoUrl = s.drivePhotoUrl;
          mergedMap[c.id] = c;
        } else {
          if (!s.drivePhotoUrl && c.drivePhotoUrl) s.drivePhotoUrl = c.drivePhotoUrl;
          mergedMap[c.id] = s;
        }
      }
    });
  }

  const mergedList = Object.keys(mergedMap).map(function (id) { return mergedMap[id]; });

  // Rewrite data rows cleanly
  if (lastRow > 1) {
    sheet.getRange(2, 1, lastRow - 1, headers.length).clearContent();
  }
  if (mergedList.length > 0) {
    const outRows = mergedList.map(function (obj, idx) { return toRowFn(obj, idx + 2); });
    sheet.getRange(2, 1, outRows.length, headers.length).setValues(outRows);
  }
  return mergedList;
}

function itemToRow(it, rowNum) {
  const photoFormula = it.drivePhotoUrl ? '=IF(P' + rowNum + '<>"", IMAGE(P' + rowNum + '), "")' : "";
  return [
    it.id || "",
    it.name || "",
    it.sku || "",
    it.category || "Other",
    it.color || "",
    it.size || "",
    Number(it.garageQty || 0),
    Number(it.reservedQty || 0),
    Number(it.carQty || 0),
    Number(it.incomingQty || 0),
    Number(it.givenOutTotal || 0),
    it.garageBin || "",
    Number(it.packSize || 1),
    Number(it.unitCost || 0),
    it.notes || "",
    it.drivePhotoUrl || "",
    photoFormula,
    Number(it.updatedAt || Date.now()),
    Boolean(it.isDeleted)
  ];
}

function rowToItem(r) {
  return {
    id: String(r[0] || "").trim(),
    name: String(r[1] || "").trim(),
    sku: String(r[2] || "").trim(),
    category: String(r[3] || "Other").trim(),
    color: String(r[4] || "").trim(),
    size: String(r[5] || "").trim(),
    garageQty: Number(r[6] || 0),
    reservedQty: Number(r[7] || 0),
    carQty: Number(r[8] || 0),
    incomingQty: Number(r[9] || 0),
    givenOutTotal: Number(r[10] || 0),
    garageBin: String(r[11] || "").trim(),
    packSize: Math.max(1, Number(r[12] || 1)),
    unitCost: Number(r[13] || 0),
    notes: String(r[14] || "").trim(),
    drivePhotoUrl: String(r[15] || "").trim(),
    updatedAt: Number(r[17] || Date.now()),
    isDeleted: String(r[18]).toLowerCase() === "true"
  };
}

function reservationToRow(res) {
  return [
    res.id || "",
    res.itemId || "",
    res.itemName || "",
    res.sku || "",
    Number(res.quantity || 1),
    res.recipient || "",
    res.storeLocation || "",
    res.status || "PROMISED",
    Boolean(res.isAllocatedFromStock),
    res.neededDate || "",
    res.notes || "",
    Number(res.createdAt || Date.now()),
    Number(res.updatedAt || Date.now())
  ];
}

function rowToReservation(r) {
  return {
    id: String(r[0] || "").trim(),
    itemId: String(r[1] || "").trim() || null,
    itemName: String(r[2] || "").trim(),
    sku: String(r[3] || "").trim(),
    quantity: Math.max(1, Number(r[4] || 1)),
    recipient: String(r[5] || "").trim(),
    storeLocation: String(r[6] || "").trim(),
    status: String(r[7] || "PROMISED").trim(),
    isAllocatedFromStock: String(r[8]).toLowerCase() !== "false",
    neededDate: String(r[9] || "").trim(),
    notes: String(r[10] || "").trim(),
    createdAt: Number(r[11] || Date.now()),
    updatedAt: Number(r[12] || Date.now())
  };
}

function activityToRow(a) {
  return [
    a.id || "",
    Number(a.timestamp || Date.now()),
    a.actionType || "HANDOUT",
    a.itemId || "",
    a.itemName || "",
    a.sku || "",
    Number(a.quantity || 1),
    a.recipient || "",
    a.storeLocation || "",
    Boolean(a.followUpRequired),
    Boolean(a.followUpCompleted),
    a.followUpDate || "",
    a.notes || "",
    Number(a.updatedAt || Date.now())
  ];
}

function rowToActivity(r) {
  return {
    id: String(r[0] || "").trim(),
    timestamp: Number(r[1] || Date.now()),
    actionType: String(r[2] || "HANDOUT").trim(),
    itemId: String(r[3] || "").trim() || null,
    itemName: String(r[4] || "").trim(),
    sku: String(r[5] || "").trim(),
    quantity: Math.max(1, Number(r[6] || 1)),
    recipient: String(r[7] || "").trim(),
    storeLocation: String(r[8] || "").trim(),
    followUpRequired: String(r[9]).toLowerCase() === "true",
    followUpCompleted: String(r[10]).toLowerCase() === "true",
    followUpDate: String(r[11] || "").trim(),
    notes: String(r[12] || "").trim(),
    updatedAt: Number(r[13] || Date.now())
  };
}

function orderToRow(o) {
  return [
    o.id || "",
    o.orderNumber || "",
    o.orderDate || "",
    o.orderedBy || "",
    o.shippingMethod || "",
    Number(o.totalCost || 0),
    o.status || "PENDING",
    o.notes || "",
    Number(o.createdAt || Date.now()),
    o.receivedAt ? Number(o.receivedAt) : "",
    Number(o.updatedAt || Date.now())
  ];
}

function rowToOrder(r) {
  return {
    id: String(r[0] || "").trim(),
    orderNumber: String(r[1] || "").trim(),
    orderDate: String(r[2] || "").trim(),
    orderedBy: String(r[3] || "").trim(),
    shippingMethod: String(r[4] || "").trim(),
    totalCost: Number(r[5] || 0),
    status: String(r[6] || "PENDING").trim(),
    notes: String(r[7] || "").trim(),
    createdAt: Number(r[8] || Date.now()),
    receivedAt: r[9] ? Number(r[9]) : null,
    updatedAt: Number(r[10] || Date.now())
  };
}

function getOrCreatePhotoFolder() {
  const folders = DriveApp.getFoldersByName(PHOTO_FOLDER_NAME);
  if (folders.hasNext()) return folders.next();
  return DriveApp.createFolder(PHOTO_FOLDER_NAME);
}

function savePhotoToDrive(folder, fileName, base64Data) {
  try {
    const bytes = Utilities.base64Decode(base64Data);
    const blob = Utilities.newBlob(bytes, "image/jpeg", fileName);
    const file = folder.createFile(blob);
    file.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
    return "https://drive.google.com/thumbnail?id=" + file.getId() + "&sz=w600";
  } catch (err) {
    return "";
  }
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
