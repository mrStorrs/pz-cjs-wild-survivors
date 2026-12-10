-- Run in a disposable profile with the supply run, resident and clothing probes.
Events.OnGameBoot.Add(function()
    local file=getFileReader("clothing-continue.txt",false)
    if file then
        local name=file:readLine()
        file:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox",name) end)
    else
        debugScenarios.OutingClothing={
            name="Outing clothing",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6 end,onStart=function() end
        }
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
    end
end)

Events.OnGameStart.Add(function()
    local actor,unpacked,checked
    local ticks=0
    local function tick()
        ticks=ticks+1
        if ticks==15 then
            local objects=getCell():getObjectListForLua()
            for i=0,objects:size()-1 do
                local resident=objects:get(i)
                if resident:getObjectName()=="WildSurvivor" then
                    local home=ResidentGameProbe.home(resident)
                    if home.probeClothing then
                        assert(home.clothingOuting==home.completedOutings and home.clothingChangedAt==172)
                        assert(ResidentGameProbe.appearance(resident)==home.probeClothing,"Continue changed the outfit")
                        print("CLOTHINGPROBE CONTINUE PASS")
                        Events.OnTick.Remove(tick)
                        return
                    end
                end
            end
            local continued=getFileReader("clothing-continue.txt",false)
            if continued then continued:close(); error("saved resident did not return") end
            getPlayer():setInvisible(true)
            actor=SupplyRunGameProbe.place(getPlayer())
            setGameSpeed(3)
        end
        if not actor then return end
        local home=ResidentGameProbe.home(actor)
        if checked then
            if OutingClothingProbe.wearingModel(actor) then
                home.probeClothing=ResidentGameProbe.appearance(actor)
                save(true)
                local writer=getFileWriter("clothing-continue.txt",true,false)
                writer:write(getWorld():getWorld())
                writer:close()
                print("CLOTHINGPROBE SAVE PASS")
                Events.OnTick.Remove(tick)
            end
        elseif home.completedOutings then
            assert(unpacked and home.completedOutings==1 and SupplyRunGameProbe.phase(actor)=="IDLE")
            assert(OutingClothingProbe.verify(actor),"clothing policy failed")
            checked=true
        else
            assert(not home.clothingOuting,"rolled before unpacking")
            if SupplyRunGameProbe.phase(actor)=="UNPACK" then unpacked=true end
        end
        assert(ticks<12000,"clothing probe timed out")
    end
    Events.OnTick.Add(tick)
end)
