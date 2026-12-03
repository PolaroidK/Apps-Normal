const { test } = require("node:test");
const assert = require("node:assert/strict");
const { NEW_APP_TOPIC, updateTopicFor } = require("../../../notificationTopics");

test("neue Apps bleiben im bestehenden globalen Topic", () => {
  assert.equal(NEW_APP_TOPIC, "app_updates");
});

test("Updates verwenden ein stabiles paketgenaues Topic", () => {
  assert.equal(
    updateTopicFor("de.solvex.store"),
    "app_update_ZGUuc29sdmV4LnN0b3Jl"
  );
  assert.equal(updateTopicFor("  de.solvex.store  "), updateTopicFor("de.solvex.store"));
  assert.equal(updateTopicFor(""), null);
});
