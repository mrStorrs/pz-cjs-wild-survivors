-- Use a disposable debug profile. The fixture unlocks nearby entrances.
Events.OnGameBoot.Add(function()
    local file=getFileReader("supply-continue.txt",false)
    if file then
        local saveName=file:readLine()
        file:close()
        Events.OnMainMenuEnter.Add(function() MainScreen.continueLatestSave("Sandbox",saveName) end)
    else
        debugScenarios.SupplyRunProbe={
            name="Supply run",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
            setSandbox=function() SandboxVars.Zombies=6 end, onStart=function() end
        }
        getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
    end
end)

local function fixture()
    local list=getCell():getObjectListForLua()
    for i=0,list:size()-1 do
        local a=list:get(i)
        if a:getObjectName()=="WildSurvivor" and ResidentGameProbe.home(a).supplyFixture then return a end
    end
end

Events.OnGameStart.Add(function()
    local ticks,actor,last=0,nil,nil
    local outside,looted,unpacked=false,false,false
    local deadLine,stage,unloaded=13000,"full",nil
    local holdChecks=0
    local function tick()
        ticks=ticks+1
        local player=getPlayer()
        if ticks==15 then
            actor=fixture()
            if actor then
                assert(SupplyRunGameProbe.phase(actor)=="IDLE" and ResidentGameProbe.home(actor).completedOutings==1,
                    "Continue resumed an incomplete outing")
                assert(SupplyRunGameProbe.protectedAfterSleep(player),"sleeping home lost across Continue")
                print("SUPPLYPROBE CONTINUE PASS")
                Events.OnTick.Remove(tick)
                return
            end
            player:setInvisible(true)
            actor=SupplyRunGameProbe.place(player)
            setGameSpeed(3)
        end
        if stage=="unloaded" and ticks>=unloaded+12 then
            assert(not fixture(),"unloaded resident still active")
            CJSWildEncounters.resume(player)
            stage="restore"
            return
        elseif stage=="restore" then
            actor=fixture()
            if actor then
                assert(SupplyRunGameProbe.phase(actor)=="IDLE" and ResidentGameProbe.home(actor).completedOutings==1)
                SupplyRunGameProbe.ready(actor)
                stage="save"
            end
            return
        end
        if not actor then return end
        local phase=SupplyRunGameProbe.phase(actor)
        local home=ResidentGameProbe.home(actor)
        if phase~=last then
            print("SUPPLYPROBE phase",stage,phase,actor:getX(),actor:getY(),ticks)
            last=phase
        end
        if stage=="full" then
            if phase=="OUT" and actor:getCurrentSquare():isOutside() then outside=true end
            if phase=="RUMMAGE" and not looted then
                assert(outside and actor:getCurrentSquare():getBuildingDef(),"did not leave home")
                assert(actor:getVariableString("PerformingAction")=="Loot" and SupplyRunGameProbe.checkCupboard(actor,player),
                    "invalid rummage, facing, player storage or base exclusion")
                SupplyRunGameProbe.followInside(actor,player)
                looted=true
            elseif phase=="BACK" and looted and outside then
                SupplyRunGameProbe.leaveFixtureBuilding(player)
                outside=false
            elseif phase=="UNPACK" then
                local building=actor:getCurrentSquare():getBuildingDef()
                assert(looted and building:getX()==home.homeX and building:getY()==home.homeY)
                unpacked=true
            elseif phase=="IDLE" and unpacked then
                assert(home.completedOutings==1,"delivery count")
                print("SUPPLYPROBE full run and exclusions PASS")
                stage="rest"
                deadLine=ticks+24
            end
        elseif stage=="rest" and ticks>=deadLine then
            assert(home.completedOutings==1,"duplicate delivery")
            SupplyRunGameProbe.ready(actor)
            stage="reserve"
        elseif stage=="reserve" and phase=="RUMMAGE" then
            SupplyRunGameProbe.reserveCupboard(actor)
            stage="protected"
        elseif stage=="protected" and phase=="IDLE" then
            assert(home.completedOutings==1,"player storage granted an outing")
            SupplyRunGameProbe.releaseCupboard()
            print("SUPPLYPROBE protected cupboard empty return PASS")
            SupplyRunGameProbe.ready(actor)
            stage="danger"
        elseif stage=="danger" and phase=="OUT" and actor:getCurrentSquare():isOutside()
                and math.abs(actor:getX()-home.returnX)+math.abs(actor:getY()-home.returnY)>3 then
            actor:setInvulnerable(true)
            SupplyRunGameProbe.surround(actor)
            stage="escape"
        elseif stage=="escape" and phase=="INTERRUPTED" and SupplyRunGameProbe.recovering(actor) then
            SupplyRunGameProbe.clearStreet()
            stage="recovery"
        elseif stage=="recovery" then
            if SupplyRunGameProbe.recovering(actor) then
                assert(phase=="INTERRUPTED","planned a return while still breaking contact")
                holdChecks=holdChecks+1
            else
                assert(holdChecks>=3,"missing quiet recovery interval")
                stage="empty"
            end
        elseif stage=="empty" and phase=="IDLE" then
            local b=actor:getCurrentSquare():getBuildingDef()
            assert(b and b:getX()==home.homeX and b:getY()==home.homeY and home.completedOutings==1,"unsafe or credited retreat")
            print("SUPPLYPROBE interrupted empty return PASS")
            SupplyRunGameProbe.ready(actor)
            stage="unload"
        elseif stage=="unload" and phase=="RUMMAGE" then
            actor:removeFromWorld()
            actor:removeFromSquare()
            actor=nil
            unloaded=ticks
            stage="unloaded"
        elseif stage=="save" and phase=="OUT" and actor:getCurrentSquare():isOutside() then
            assert(home.completedOutings==1,"unload granted delivery")
            SupplyRunGameProbe.sleepAtFixture(player)
            assert(SupplyRunGameProbe.protectedAfterSleep(player),"sleeping home lost after leaving")
            print("SUPPLYPROBE sleeping home protected PASS")
            save(true)
            local writer=getFileWriter("supply-continue.txt",true,false)
            writer:write(getWorld():getWorld())
            writer:close()
            local timings=SupplyRunGameProbe.timings()
            assert(timings,"missing search timings")
            print("SUPPLYPROBE search ns",timings)
            print("SUPPLYPROBE SAVE PASS")
            Events.OnTick.Remove(tick)
        end
        assert(ticks<15500,"supply run timed out in "..stage.."/"..phase)
    end
    Events.OnTick.Add(tick)
end)
