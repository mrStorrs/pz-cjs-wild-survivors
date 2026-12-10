-- Run with the SupplyRun and Resident native probes in a disposable debug profile.
Events.OnGameBoot.Add(function()
    local file = getFileReader("meal-continue.txt", false)
    if file then
        local world = file:readLine()
        file:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox", world) end)
    else
        debugScenarios.ResidentMealProbe = {
            name="Resident meal", forceLaunch=true, startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6 end, onStart=function() end
        }
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch", true)
    end
end)

Events.OnGameStart.Add(function()
    local actor, home, food, drink, threat, lastPhase, testedPreference, observing
    local ticks, stage = 0, "eat"
    local function tick()
        ticks = ticks + 1
        if ticks == 15 then
            local player = getPlayer()
            local list = getCell():getObjectListForLua()
            for i=0,list:size()-1 do
                local a = list:get(i)
                if a:getObjectName() == "WildSurvivor" then
                    local data = ResidentGameProbe.home(a)
                    if data.supplyFixture then
                        assert(SupplyRunGameProbe.phase(a)=="IDLE" and data.completedOutings==3 and data.mealProbeInFlight)
                        assert((data.foodServings or 0)==data.mealProbeFood and (data.drinkServings or 0)==data.mealProbeDrink)
                        print("MEALPROBE CONTINUE PASS")
                        Events.OnTick.Remove(tick)
                        return
                    end
                end
            end
            player:setInvisible(true)
            actor = SupplyRunGameProbe.place(player)
            actor:setInvulnerable(true)
            home = ResidentGameProbe.home(actor)
            setGameSpeed(3)
        end
        if not actor then return end
        local phase = SupplyRunGameProbe.phase(actor)
        if phase ~= lastPhase then
            print("MEALPROBE phase", stage, phase, ticks)
            lastPhase = phase
        end
        if phase=="UNPACK" and not observing then
            SupplyRunGameProbe.followInside(actor, getPlayer())
            observing = true
        elseif phase=="IDLE" and observing then
            SupplyRunGameProbe.leaveFixtureBuilding(getPlayer())
            observing = false
        end
        if not testedPreference and phase=="RUMMAGE" then
            assert(ResidentMealGameProbe.kitchenPreference(actor, getPlayer()), "low supplies did not select the kitchen")
            SupplyRunGameProbe.resetSamples()
            testedPreference = true
            print("MEALPROBE kitchen preference PASS")
        end
        if stage=="eat" and phase=="EAT" and ResidentMealGameProbe.playing(actor, true) then
            food = home.foodServings
            stage = "ate"
        elseif stage=="ate" and phase=="IDLE" then
            assert(food>0 and home.foodServings==food-1 and home.completedOutings==1)
            print("MEALPROBE visible eating and debit PASS")
            SupplyRunGameProbe.ready(actor)
            stage = "drink"
        elseif stage=="drink" and phase=="DRINK" and ResidentMealGameProbe.playing(actor, false) then
            drink = home.drinkServings
            stage = "drank"
        elseif stage=="drank" and phase=="IDLE" then
            assert(drink>0 and home.drinkServings==drink-1 and home.completedOutings==2)
            print("MEALPROBE visible drinking and debit PASS")
            SupplyRunGameProbe.ready(actor)
            stage = "interrupt"
        elseif stage=="interrupt" and (phase=="EAT" or phase=="DRINK") then
            food, drink = home.foodServings or 0, home.drinkServings or 0
            home.mealProbeFood, home.mealProbeDrink = food, drink
            home.mealProbeInFlight = true
            save(true)
            local writer = getFileWriter("meal-continue.txt",true,false)
            writer:write(getWorld():getWorld())
            writer:close()
            home.mealProbeInFlight = false
            threat = addZombiesInOutfit(actor:getXi(),actor:getYi(),0,1,"Farmer",50)
            stage = "danger"
        elseif stage=="danger" and phase=="IDLE" then
            assert(home.completedOutings==3 and food==(home.foodServings or 0) and drink==(home.drinkServings or 0))
            assert(actor:getVariableString("PerformingAction")~="eat" and actor:getVariableString("PerformingAction")~="drink")
            for i=0,threat:size()-1 do
                local zombie = threat:get(i)
                zombie:removeFromWorld()
                zombie:removeFromSquare()
            end
            print("MEALPROBE search ns", SupplyRunGameProbe.timings())
            print("MEALPROBE danger interruption and mid-meal save PASS")
            print("MEALPROBE SAVE PASS")
            Events.OnTick.Remove(tick)
        end
        assert(ticks<13500, "meal timed out in "..stage.."/"..phase)
    end
    Events.OnTick.Add(tick)
end)
