Events.OnGameBoot.Add(function()
    local file=getFileReader("range-world.txt",false)
    if file then
        local name=file:readLine()
        file:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox",name) end)
    else
        debugScenarios.RangedAudit={name="Ranged supply audit",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6 end,onStart=function() end}
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
    end
end)
Events.OnGameStart.Add(function()
    local tick=0
    local function run()
        tick=tick+1
        if tick~=25 then return end
        Events.OnTick.Remove(run)
        local file=getFileReader("range-world.txt",false)
        if file then
            file:close()
            local objects=getCell():getObjectListForLua()
            local seen=0
            local enabled=getActivatedMods():contains("GunsOfMarz") and getActivatedMods():contains("Fletcher")
            for i=0,objects:size()-1 do
                local a=objects:get(i)
                local home=a:getObjectName()=="WildSurvivor" and ResidentGameProbe.home(a)
                if home and (home.probeGun or home.probeBow) then
                    if enabled then
                        assert(RangedGameProbe.restored(a),"restored kit")
                        assert(a:getPrimaryHandItem():getID()==(home.probeGun or home.probeBow),"saved weapon was not re-equipped")
                    else
                        assert(a:getPrimaryHandItem():getID()==home.probeBackup and home.rangeDormant)
                        assert(home.bowShots==(home.probeGun and 2 or 0))
                    end
                    seen=seen+1
                end
            end
            assert(seen==2,"Missing saved residents")
            if not enabled then save(true) end
            print(enabled and "RANGEPROBE CONTINUE PASS" or "RANGEPROBE DORMANT PASS")
        else
            local a=SupplyRunGameProbe.place(getPlayer())
            local receipt=RangedGameProbe.verify(a,getPlayer())
            assert(receipt,"ranged state trial")
            print("RANGEPROBE kit",receipt)
            assert(RangedGameProbe.secondBow(getPlayer()),"bow resident was not prepared")
            save(true)
            local writer=getFileWriter("range-world.txt",true,false)
            writer:write(getWorld():getWorld())
            writer:close()
            print("RANGEPROBE SAVE PASS")
        end
    end
    Events.OnTick.Add(run)
end)
