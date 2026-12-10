if isClient() or isServer() or not getActivatedMods():contains("GunsOfMarz") then return end

local stats = require("WeaponSystems/Utils/StatsFactory")
local magazines = require("WeaponSystems/Utils/Magazine")

local function fit(gun, partType, itemType, restore)
    local part = gun:getWeaponPart(partType)
    if part then return part:getFullType() == itemType and part:getMountOn():contains(gun:getFullType()) end
    if restore then return false end
    part = instanceItem(itemType)
    if not part or part:getPartType() ~= partType or not part:getMountOn():contains(gun:getFullType()) then return false end
    gun:attachWeaponPart(part)
    return gun:getWeaponPart(partType) == part
end

CJSWildRangedItems = {}
function CJSWildRangedItems.configure(gun, restore)
    if not fit(gun, "CanonMount", "MarzGuns.Pistol_Muzzle_Mount_Device", restore)
        or not fit(gun, "Canon", "MarzGuns.Shh9_Suppressor", restore) then return false end
    if not restore then
        magazines.SaveMagazineType(gun, gun:getMagazineType())
    end
    magazines.RestoreMagazineType(gun)
    stats.ReapplyAllModifiers(gun)
    return gun:getSoundRadius() < gun:getScriptItem():getSoundRadius()
end
