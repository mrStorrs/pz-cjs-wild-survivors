-- Run in a disposable profile with the resident and supply run test classes.
Events.OnGameBoot.Add(function()
    local file=getFileReader("melee-continue.txt",false)
    if file then
        local name=file:readLine()
        file:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox", name) end)
    else
        debugScenarios.OutingMelee={
            name="Outing melee",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6 end, onStart=function() end
        }
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
    end
end)

Events.OnGameStart.Add(function()
    local ticks, actor, stage=0,nil,"reserve"
    local function tick()
        ticks=ticks+1
        if ticks==15 then
            local objects=getCell():getObjectListForLua()
            for i=0,objects:size()-1 do
                local resident=objects:get(i)
                if resident:getObjectName()=="WildSurvivor" and ResidentGameProbe.home(resident).probeMachete then
                    actor=resident
                    stage="continue"
                end
            end
            if not actor then
                local continued=getFileReader("melee-continue.txt",false)
                if continued then continued:close(); error("saved resident did not return") end
                getPlayer():setInvisible(true)
                actor=SupplyRunGameProbe.place(getPlayer())
                assert(OutingMeleeProbe.prepare(actor), "starting tiers")
                setGameSpeed(3)
            end
        end
        if not actor then return end
        local home=ResidentGameProbe.home(actor)
        if stage=="reserve" and SupplyRunGameProbe.phase(actor)=="RUMMAGE" then
            SupplyRunGameProbe.reserveCupboard(actor)
            stage="interrupted"
        elseif stage=="interrupted" and SupplyRunGameProbe.phase(actor)=="IDLE" then
            assert(home.completedOutings==2 and home.meleeOuting==2 and home.earnedMeleeTier==1)
            assert(actor:getPrimaryHandItem():getID()==home.probePin,"interrupted outing equipped a weapon")
            SupplyRunGameProbe.releaseCupboard()
            SupplyRunGameProbe.ready(actor)
            stage="first"
            print("MELEEPROBE interrupted PASS")
        elseif stage=="first" and home.completedOutings==3 and OutingMeleeProbe.rendered(actor) then
            assert(SupplyRunGameProbe.phase(actor)=="IDLE" and home.meleeOuting==3)
            assert(OutingMeleeProbe.prepareHeavy(actor), "tier 2 or enrollment checks")
            SupplyRunGameProbe.ready(actor)
            stage="heavy"
            print("MELEEPROBE lead pipe PASS")
        elseif stage=="heavy" and home.completedOutings==13 and OutingMeleeProbe.rendered(actor) then
            assert(SupplyRunGameProbe.phase(actor)=="IDLE" and home.meleeOuting==13)
            assert(OutingMeleeProbe.verifyCap(actor), "tier cap")
            home.probeMachete=actor:getPrimaryHandItem():getID()
            home.probeEnrolled=home.meleeEnrolledAt
            save(true)
            local writer=getFileWriter("melee-continue.txt",true,false)
            writer:write(getWorld():getWorld())
            writer:close()
            print("MELEEPROBE SAVE PASS")
            Events.OnTick.Remove(tick)
        elseif stage=="continue" and OutingMeleeProbe.rendered(actor) then
            assert(home.meleeOuting==14 and home.completedOutings==14 and home.meleeEnrolledAt==home.probeEnrolled)
            assert(actor:getPrimaryHandItem():getID()==home.probeMachete)
            assert(OutingMeleeProbe.verifyCap(actor), "Continue changed equipment or progression")
            print("MELEEPROBE CONTINUE PASS")
            Events.OnTick.Remove(tick)
        end
        assert(ticks<18000,"melee probe stalled in "..stage)
    end
    Events.OnTick.Add(tick)
end)
