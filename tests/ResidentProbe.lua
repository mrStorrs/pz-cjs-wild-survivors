-- Use only in a fresh isolated debug profile. The probe saves and reloads its own world.
Events.OnGameBoot.Add(function()
    local file = getFileReader("resident-continue.txt", false)
    if file then
        local saveName = file:readLine()
        file:close()
        Events.OnMainMenuEnter.Add(function()
            MainScreen.continueLatestSave("Sandbox", saveName)
        end)
    else
        debugScenarios.ResidentProbe = {
            name = "Resident probe", forceLaunch = true, startLoc = {x=10835,y=10144,z=0},
            setSandbox = function() SandboxVars.Zombies = 6 end,
            onStart = function() end
        }
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch", true)
    end
end)

local function residents()
    local found = {}
    local objects = getCell():getObjectListForLua()
    for i=0,objects:size()-1 do
        local a = objects:get(i)
        if a:getObjectName()=="WildSurvivor" then found[#found+1]=a end
    end
    return found
end

local function signature(a, ammo)
    local hand = a:getPrimaryHandItem()
    assert(hand:getFullType()=="Base.Pistol" and hand:getCurrentAmmoCount()==ammo and hand:isContainsClip())
    assert(hand:getAllWeaponParts():size()==1)
    assert(a:getSecondaryHandItem()==hand and a:getAttachedItem("Holster Right")==hand)
    local appearance = ResidentGameProbe.appearance(a)
    local items = a:getInventory():getItems()
    local ids = {}
    for i=0,items:size()-1 do
        local item = items:get(i)
        ids[#ids+1] = item:getFullType()..":"..item:getID()
    end
    table.sort(ids)
    return appearance.."|"..table.concat(ids,"|")
end

Events.OnGameStart.Add(function()
    local ticks = 0
    local phase = ModData.getOrCreate("CJSResidentTest")
    local first, dead, optional
    local function test()
        ticks=ticks+1
        if ticks==10 then
            for i=1,450 do CJSWildEncounters.check(getPlayer()) end
        elseif ticks==18 then
            local actors = residents()
            if phase.expected then
                for _,a in ipairs(actors) do
                    if a:getPrimaryHandItem():getFullType()=="Base.Pistol" then first=a end
                end
                assert(first and signature(first, 3)==phase.expected, "Continue changed equipment or appearance")
                local homes=ModData.getOrCreate("CJSWildSurvivorHomes")
                assert(homes[phase.deadHome].dead,"dead resident returned")
                assert(homes[phase.corruptKey].equipment[1]=="!", "damaged record was overwritten")
                assert(homes[phase.optionalKey].equipment[1]==phase.optionalBlock, "missing nested item was discarded")
                for _,a in ipairs(actors) do
                    assert(ResidentGameProbe.home(a) ~= homes[phase.optionalKey], "incomplete resident was restored")
                end
                print("RESIDENTPROBE CONTINUE PASS")
                Events.OnTick.Remove(test)
                return
            end
            assert(#actors==2, "spawn count "..#actors)
            dead,first=actors[1],actors[2]
            local hand=first:getInventory():AddItem("Base.Pistol")
            hand:setCurrentAmmoCount(5)
            hand:setContainsClip(true)
            hand:attachWeaponPart(instanceItem("Base.Laser"))
            first:setPrimaryHandItem(hand)
            first:setSecondaryHandItem(hand)
            first:setAttachedItem("Holster Right",hand)
            first:getInventory():AddItem("Base.Bullets9mm")
            phase.expected=signature(first, 5)
            local bag=dead:getInventory():AddItem("Base.Bag_Schoolbag")
            assert(bag:getInventory():AddItem("ResidentProbe.OptionalItem"), "missing fixture item")
            CJSWildEncounters.save()
            local damaged=ResidentGameProbe.home(dead)
            local healthy=ResidentGameProbe.home(first)
            local backup=damaged.equipment[1]
            optional={female=damaged.female,returnX=damaged.returnX,returnY=damaged.returnY,equipment=damaged.equipment}
            ResidentGameProbe.failWrites(dead)
            hand:setCurrentAmmoCount(4)
            local before=healthy.equipment[1]
            CJSWildEncounters.save()
            assert(healthy.equipment[1]~=before and damaged.equipment[1]==backup,"writer failure leaked across homes")
            hand:setCurrentAmmoCount(5)
            dead:removeFromWorld()
            dead:removeFromSquare()
        elseif ticks==20 then
            assert(#residents()==1,"failed writer left active actor")
            CJSWildEncounters.resume(getPlayer())
        elseif ticks==21 then
            for _,a in ipairs(residents()) do
                if a~=first then a:setHealth(0) end
            end
        elseif ticks==22 then
            local homes=ModData.getOrCreate("CJSWildSurvivorHomes")
            for k,h in pairs(homes) do if h.dead then phase.deadHome=k end end
            assert(phase.deadHome and #residents()==1,"missing tombstone")
            local sx = math.floor((getPlayer():getX()-52)/32)
            local sy = math.floor((getPlayer():getY()-52)/32)
            local corruptKey = sx..","..sy
            assert(not homes[corruptKey], "fixture sector occupied")
            do
                phase.corruptKey=corruptKey
                homes[corruptKey]={female=false,returnX=first:getX(),returnY=first:getY(),equipment={"!"}}
            end
            first:removeFromWorld()
            first:removeFromSquare()
        elseif ticks==24 or ticks==30 then
            assert(#residents()==0, "unloaded actor still active")
            CJSWildEncounters.resume(getPlayer())
        elseif ticks==28 or ticks==34 then
            local loaded=residents()
            assert(#loaded==1 and signature(loaded[1], 5)==phase.expected,"duplicate or rerolled resident")
            if ticks==28 then
                loaded[1]:removeFromWorld()
                loaded[1]:removeFromSquare()
            else
                loaded[1]:getPrimaryHandItem():setCurrentAmmoCount(3)
                phase.expected=signature(loaded[1], 3)
                local homes=ModData.getOrCreate("CJSWildSurvivorHomes")
                local sx=math.floor((getPlayer():getX()-52)/32)
                local sy=math.floor((getPlayer():getY()-52)/32)
                phase.optionalKey=sx..","..(sy+1)
                assert(not homes[phase.optionalKey], "fixture sector occupied")
                homes[phase.optionalKey]=optional
                phase.optionalBlock=optional.equipment[1]
                save(true)
                local writer=getFileWriter("resident-continue.txt",true,false)
                writer:write(getWorld():getWorld())
                writer:close()
                print("RESIDENTPROBE SAVE PASS")
                Events.OnTick.Remove(test)
            end
        end
    end
    Events.OnTick.Add(test)
end)
