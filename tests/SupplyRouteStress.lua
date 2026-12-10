-- Disposable busy-neighborhood fixture. Nearby buildings contain only unsuitable, previously moved storage.
Events.OnGameBoot.Add(function()
    debugScenarios.SupplyStress={
        name="Supply search stress",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
        setSandbox=function() SandboxVars.Zombies=6 end,onStart=function() end
    }
    getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
end)
Events.OnGameStart.Add(function()
    local ticks,speed=0,0
    local function tick()
        ticks=ticks+1
        if ticks==15 then
            getPlayer():setInvisible(true)
            SupplyRunGameProbe.place(getPlayer())
            SupplyRunGameProbe.occupiedNeighborhood(getPlayer())
            setGameSpeed(1)
        end
        if ticks<16 or ticks%12~=0 then return end
        SupplyRunGameProbe.repeatSearches()
        local sampled=SupplyRunGameProbe.pairSamples()
        if speed==0 and sampled>=50 then
            SupplyRunGameProbe.resetSamples()
            speed=1
        elseif speed>0 and sampled>=100 then
            assert(getGameSpeed()==speed,"incorrect stress speed")
            local timings=SupplyRunGameProbe.timings()
            assert(timings,"missing route timing")
            print("SUPPLYPROBE stress",speed,timings)
            if speed==3 then
                print("SUPPLYPROBE STRESS PASS")
                Events.OnTick.Remove(tick)
            else
                speed=3
                setGameSpeed(speed)
                SupplyRunGameProbe.resetSamples()
            end
        end
    end
    Events.OnTick.Add(tick)
end)
