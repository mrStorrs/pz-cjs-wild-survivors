Events.OnGameBoot.Add(function()
    local f = getFileReader("sleep-continue.txt",false)
    if f then
        local world = f:readLine()
        f:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox", world) end)
    else
        debugScenarios.ResidentSleepProbe = {name="Resident sleep",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6; SandboxVars.SurvivorHouseChance=1 end,onStart=function() end}
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
    end
end)

Events.OnGameStart.Add(function()
    local t, stage, previous, since = 0, "outing", nil, 0
    local actor, home, threat, ate, unpack, observed, deliveries, intercepted
    local function tick()
        t = t + 1
        if t == 10 then
            local player = getPlayer()
            player:setInvisible(true)
            actor = ResidentSleepGameProbe.restored(player)
            if actor then
                home = ResidentGameProbe.home(actor)
                assert(home.sleepFixtureWake and actor:isAsleep() and home.sleepWakeHour==home.sleepFixtureWake, "sleep not restored")
                stage = "pound"
            else
                ResidentSleepGameProbe.advanceTo(16)
                actor = ResidentSleepGameProbe.place(player)
                home = ResidentGameProbe.home(actor)
                actor:setInvulnerable(true)
                ResidentSleepGameProbe.schedule(actor,false)
                print("SLEEPPROBE individual bedtime and fatigue PASS")
            end
            setGameSpeed(3)
        end
        if not actor then return end
        if actor:isAsleep() and not observed then
            ResidentSleepGameProbe.observe(actor,getPlayer())
            ISUIHandler.setVisibleAllUI(false)
            getPlayerInfoPanel(0):setVisible(false)
            getPlayerInventory(0):setVisible(false)
            getPlayerLoot(0):setVisible(false)
            getPlayerHotbar(0):setVisible(false)
            observed=true
        end
        local phase = SupplyRunGameProbe.phase(actor)
        if phase ~= previous then
            print("SLEEPPROBE phase",stage,phase,t,actor:getX(),actor:getY())
            previous = phase
            print("SLEEPPROBE state",actor:isAsleep(),actor:getAnimationStateName(),home.sleepWakeHour,home.sleepRetryHour)
            if phase == "SLEEP_HOME" then
                SupplyRunGameProbe.resetSamples()
                if stage=="outing" then ResidentSleepGameProbe.reopen() end
            end
        end
        if stage == "outing" then
            if phase == "UNPACK" and not unpack then
                unpack = true
                ResidentSleepGameProbe.advanceTo(23.6)
                ResidentSleepGameProbe.openEntrance(actor)
            elseif phase == "EAT" and not ate then
                ResidentSleepGameProbe.schedule(actor,true)
                ate = home.foodServings
                setGameSpeed(1)
            elseif actor:isAsleep() and ResidentSleepGameProbe.pose(actor) then
                assert(unpack and ate and home.foodServings==ate-1 and home.completedOutings==1)
                assert(ResidentSleepGameProbe.entranceClosed(),"entrance open")
                assert(home.sleepWakeHour>getGameTime():getWorldAgeHours())
                print("SLEEPPROBE unpack eat close and native sleep PASS")
                print("SLEEPPROBE night planning ns",SupplyRunGameProbe.timings())
                since=t
                stage="sleeping"
            end
        elseif stage=="sleeping" and t-since==150 then
                print("SLEEPPROBE picture bed")
        elseif stage=="sleeping" and t-since>300 then
                print("SLEEPPROBE resting",ResidentSleepGameProbe.restingTimes())
                local before=home.sleepWakeHour
                SupplyRunGameProbe.leaveFixtureBuilding(getPlayer())
                observed=false
                actor:removeFromWorld()
                actor:removeFromSquare()
                ResidentSleepGameProbe.partialStream(actor,getPlayer())
                print("SLEEPPROBE partial bedside/furniture stream PASS")
                setGameSpeed(3)
                ResidentSleepGameProbe.advanceTo(10)
                assert(home.sleepWakeHour==before, "unloaded resident received AI")
                CJSWildEncounters.resume(getPlayer())
                actor=ResidentSleepGameProbe.restored(getPlayer())
                assert(actor and not actor:isAsleep() and not home.sleepWakeHour,"overdue sleep on return")
                print("SLEEPPROBE overdue sleep resolved on return PASS")
                stage = "morning"
        elseif stage == "morning" and not actor:isAsleep() and phase=="OUT" then
            assert(not home.sleepWakeHour and not actor:getBed())
            print("SLEEPPROBE morning outing PASS")
            ResidentSleepGameProbe.advanceTo(23.6)
            deliveries=home.completedOutings
            threat=ResidentSleepGameProbe.pursue(actor)
            stage="delay"
            since=t
        elseif stage=="delay" then
            if threat:getTarget()==actor and phase~="OUT" then intercepted=true end
            assert(not actor:isAsleep() and not home.sleepWakeHour and home.completedOutings==deliveries,"pursued delivery or sleep completed")
            if t-since>110 then
                assert(intercepted,"pursuit never interrupted the evening routine")
                threat:removeFromWorld()
                threat:removeFromSquare()
                stage="quiet"
                print("SLEEPPROBE pursuit delayed bedtime PASS")
            end
        elseif stage=="quiet" and actor:isAsleep() and ResidentSleepGameProbe.pose(actor) then
            SupplyRunGameProbe.leaveFixtureBuilding(getPlayer())
            observed=false
            print("SLEEPPROBE accelerated night planning ns",SupplyRunGameProbe.timings())
            home.sleepFixtureWake=home.sleepWakeHour
            save(true)
            local w=getFileWriter("sleep-continue.txt",true,false)
            w:write(getWorld():getWorld())
            w:close()
            print("SLEEPPROBE SAVE PASS")
            Events.OnTick.Remove(tick)
        elseif stage=="pound" and ResidentSleepGameProbe.pose(actor) then
            print("SLEEPPROBE visible bedroom")
            threat=ResidentSleepGameProbe.outsideBedroom(actor)
            stage="quietWindow"
            since=t
        elseif stage=="quietWindow" then
            assert(actor:isAsleep(),"quiet zombie outside woke resident")
            if t-since==160 then print("SLEEPPROBE picture bed") end
            if t-since>230 then
                ResidentSleepGameProbe.holdExits(actor)
                ResidentSleepGameProbe.startPounding(actor,threat)
                stage="woken"
                since=t
            end
        elseif stage=="woken" then
            if not actor:isAsleep() then
                assert(actor:isOnBed() and actor:getBed() and not home.sleepWakeHour and getGameTime():getWorldAgeHours()<home.sleepFixtureWake,"woke into occupied exit")
                ResidentSleepGameProbe.clearExits()
                stage="exit"
                since=t
            else
                assert(t-since<100,"bedroom pounding did not wake resident")
            end
        elseif stage=="exit" then
            if not actor:isOnBed() then
                assert(not actor:getBed() and actor:isCollidable(),"released exit did not restore standing")
                print("SLEEPPROBE restored sleep and pounding wake PASS")
                ResidentSleepGameProbe.stageCouch(actor,threat)
                stage="couch"
                since=t
            else
                assert(t-since<100,"resident did not use newly cleared exit")
            end
        end
        if stage=="couch" and t-since==100 then
            assert(ResidentSleepGameProbe.pose(actor),"couch pose missing")
            print("SLEEPPROBE picture couch")
        elseif stage=="couch" and t-since>=190 then
            print("SLEEPPROBE CONTINUE PASS")
            Events.OnTick.Remove(tick)
        end
        assert(t<14000,"sleep trial stalled in "..stage.."/"..phase)
    end
    Events.OnTick.Add(tick)
end)
